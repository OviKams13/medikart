import {
  getAuth,
  onAuthStateChanged,
  PhoneAuthProvider,
  signInWithCredential,
  signInWithPhoneNumber,
  signOut,
  verifyPhoneNumber,
} from '@react-native-firebase/auth';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { useEffect, useRef, useState } from 'react';
import { View } from 'react-native';
import { useApiErrorMessage } from '../api';
import type { AuthStackParamList } from '../app/navigation/types';
import { AppText, Button, Loader, ScreenContainer } from '../components';
import { useTranslation } from '../i18n';
import { useTheme } from '../theme';
import { AuthHeader } from './AuthHeader';
import { AUTO_RETRIEVAL_SECONDS, OTP_LENGTH, otpErrorKey, RESEND_DELAY_SECONDS } from './otp';
import type { OtpErrorKey } from './otp';
import { OtpInput, type OtpFieldRef } from './OtpInput';
import { useCompleteSignIn } from './useCompleteSignIn';

export type OtpVerificationScreenProps = NativeStackScreenProps<
  AuthStackParamList,
  'OtpVerification'
>;

/** `verified`: Firebase accepted the person, our server is now asked for the account. */
type Phase = 'sending' | 'ready' | 'verifying' | 'verified';

/**
 * Code verification (report EF-04). Sends the SMS on arrival, submits by itself on the sixth
 * digit, offers another SMS after 30 seconds. Android may read the SMS on its own and sign the
 * person in without any typing: the auth state listener catches that case.
 */
export function OtpVerificationScreen({ navigation, route }: OtpVerificationScreenProps) {
  const { phone } = route.params;
  const theme = useTheme();
  const { t } = useTranslation();
  const apiErrorMessage = useApiErrorMessage();
  const completeSignIn = useCompleteSignIn(navigation);
  const input = useRef<OtpFieldRef>(null);

  const [phase, setPhase] = useState<Phase>('sending');
  const [code, setCode] = useState('');
  const [verificationId, setVerificationId] = useState<string | null>(null);
  const [errorKey, setErrorKey] = useState<OtpErrorKey | null>(null);
  const [accountError, setAccountError] = useState<string | null>(null);
  const [resendAt, setResendAt] = useState<number | null>(null);
  const [secondsLeft, setSecondsLeft] = useState(0);
  const verified = useRef(false);
  const mounted = useRef(true);

  const askAccount = async () => {
    setAccountError(null);
    try {
      await completeSignIn();
    } catch (error) {
      if (mounted.current) setAccountError(apiErrorMessage(error));
    }
  };

  // Reached from the typed code, or from Android reading the SMS: only the first one counts.
  const onVerified = () => {
    if (verified.current || !mounted.current) return;
    verified.current = true;
    setPhase('verified');
    setErrorKey(null);
    askAccount();
  };
  const onVerifiedRef = useRef(onVerified);
  useEffect(() => {
    onVerifiedRef.current = onVerified;
  });

  // A countdown of a duration on this screen, not a business date: the phone clock is enough.
  const codeSent = (id: string) => {
    setVerificationId(id);
    setResendAt(Date.now() + RESEND_DELAY_SECONDS * 1000);
    setSecondsLeft(RESEND_DELAY_SECONDS);
    setPhase('ready');
  };

  const failed = (error: unknown) => {
    const key = otpErrorKey(error);
    setErrorKey(key);
    setPhase('ready');
    // A wrong or expired code is useless; after a network failure it can be sent again.
    if (key === 'errorWrongCode' || key === 'errorExpired') {
      setCode('');
      input.current?.focus();
    }
    if (key === 'errorExpired') setResendAt(null);
  };

  useEffect(() => {
    mounted.current = true;
    let unsubscribe: (() => void) | undefined;
    const send = async () => {
      const auth = getAuth();
      // A Firebase session left from an earlier attempt must not count as this verification.
      if (auth.currentUser) await signOut(auth).catch(() => undefined);
      if (!mounted.current) return;
      unsubscribe = onAuthStateChanged(auth, (user) => {
        if (user?.phoneNumber === phone) onVerifiedRef.current();
      });
      try {
        const confirmation = await signInWithPhoneNumber(auth, phone);
        if (mounted.current && !verified.current && confirmation.verificationId) {
          codeSent(confirmation.verificationId);
        }
      } catch (error) {
        if (mounted.current && !verified.current) failed(error);
      }
    };
    send();
    return () => {
      mounted.current = false;
      unsubscribe?.();
    };
    // Once per number: `codeSent` and `failed` only set state.
  }, [phone]);

  useEffect(() => {
    if (resendAt === null) {
      setSecondsLeft(0);
      return;
    }
    const tick = () => setSecondsLeft(Math.max(0, Math.ceil((resendAt - Date.now()) / 1000)));
    tick();
    const timer = setInterval(tick, 500);
    return () => clearInterval(timer);
  }, [resendAt]);

  const submit = async (id: string, typed: string) => {
    setErrorKey(null);
    setPhase('verifying');
    try {
      await signInWithCredential(getAuth(), PhoneAuthProvider.credential(id, typed));
      onVerified();
    } catch (error) {
      if (mounted.current && !verified.current) failed(error);
    }
  };

  // Automatic submission on the sixth digit, also when the digits came before the SMS answer.
  useEffect(() => {
    if (code.length === OTP_LENGTH && verificationId && !verified.current) {
      submit(verificationId, code);
    }
    // Only a new code or a new SMS submits: a failure must not send the same code again.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [code, verificationId]);

  // `signInWithPhoneNumber` cannot force a new SMS; `verifyPhoneNumber` can.
  const resend = () => {
    setErrorKey(null);
    setCode('');
    setVerificationId(null);
    setResendAt(null);
    setPhase('sending');
    verifyPhoneNumber(getAuth(), phone, AUTO_RETRIEVAL_SECONDS, true).on(
      'state_changed',
      (snapshot) => {
        if (!mounted.current || verified.current) return;
        if (snapshot.state === 'sent') {
          codeSent(snapshot.verificationId);
        } else if (snapshot.state === 'verified' && snapshot.code) {
          // Android read the SMS: fill the boxes, which submits.
          codeSent(snapshot.verificationId);
          setCode(snapshot.code);
        } else if (snapshot.state === 'error') {
          failed(snapshot.error);
        }
      },
    );
    input.current?.focus();
  };

  const busy = phase === 'sending' || phase === 'verifying';
  const canRetry =
    phase === 'ready' && verificationId !== null && code.length === OTP_LENGTH && errorKey !== null;

  return (
    <ScreenContainer scroll>
      <View style={{ gap: theme.spacing.xl }}>
        <AuthHeader
          title={t('screens.otp')}
          backLabel={t('common.back')}
          onBack={() => navigation.goBack()}
        />
        <AppText testID="otp-phone" align="center">
          {t(phase === 'sending' ? 'otp.sendingTo' : 'otp.sentTo', { phone })}
        </AppText>
        <OtpInput
          ref={input}
          value={code}
          onChange={(next) => {
            if (phase === 'verifying' || phase === 'verified') return;
            setErrorKey(null);
            setCode(next);
          }}
          accessibilityLabel={t('otp.codeLabel')}
          invalid={errorKey === 'errorWrongCode'}
        />
        {errorKey ? (
          <AppText testID="otp-error" color="danger" align="center" accessibilityRole="alert">
            {t(`otp.${errorKey}`)}
          </AppText>
        ) : null}
        {busy ? <Loader accessibilityLabel={t('common.loading')} /> : null}
        {canRetry ? (
          <Button
            testID="otp-retry"
            title={t('common.retry')}
            onPress={() => submit(verificationId, code)}
          />
        ) : null}
        {phase === 'verified' ? (
          accountError ? (
            <View style={{ gap: theme.spacing.md }}>
              <AppText color="danger" align="center" accessibilityRole="alert">
                {accountError}
              </AppText>
              <Button testID="otp-account-retry" title={t('common.retry')} onPress={askAccount} />
            </View>
          ) : (
            <Loader accessibilityLabel={t('common.loading')} />
          )
        ) : null}
        {phase === 'ready' ? (
          secondsLeft > 0 ? (
            <AppText testID="otp-countdown" variant="label" color="textSecondary" align="center">
              {t('otp.resendIn', { seconds: secondsLeft })}
            </AppText>
          ) : (
            <Button
              testID="otp-resend"
              variant="secondary"
              title={t('otp.resend')}
              onPress={resend}
            />
          )
        ) : null}
      </View>
    </ScreenContainer>
  );
}
