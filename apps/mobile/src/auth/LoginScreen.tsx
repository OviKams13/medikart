import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import type { CountryCode } from 'libphonenumber-js/max';
import { useMemo, useState } from 'react';
import { Image, View } from 'react-native';
import { useApiErrorMessage } from '../api';
import type { AuthStackParamList } from '../app/navigation/types';
import { noticeDismissed, useAppDispatch, useAppSelector } from '../app/store';
import { AppText, Button } from '../components';
import { useErrorMessage, useLocale, useTranslation } from '../i18n';
import { useTheme } from '../theme';
import { AuthArt } from './AuthArt';
import { AuthScreenLayout } from './AuthLayout';
import { CountryPicker } from './CountryPicker';
import { toCountry } from './countries';
import {
  canReceiveSms,
  DEFAULT_COUNTRY,
  parseLocalNumber,
  sanitizePhoneInput,
  type PhoneInputResult,
} from './phone';
import { googleErrorKey, signInWithGoogle } from './google';
import { useGoogleWebClientId } from './googleConfig';
import { PhoneField } from './PhoneField';
import { useCompleteSignIn } from './useCompleteSignIn';

export type LoginScreenProps = NativeStackScreenProps<AuthStackParamList, 'Login'>;

/**
 * Google's "G" mark, as shipped by Google Play services (a dependency of Google Sign-In): an
 * Android drawable, found by its name.
 */
const GOOGLE_MARK = { uri: 'googleg_standard_color_18' };

/**
 * Login (report EF-03, D1.1-05, D1.1-06): illustration, country code (DRC +243 first), number,
 * "continue with phone number" and "continue with Google". No native header.
 *
 * The number is checked with libphonenumber and converted to E.164. When it is valid, the screen
 * hands it to the next step (`OtpVerification`, 5.10, which sends the code). The error appears
 * when the patient submits, or leaves the field with something typed, and then follows the typing.
 */
export function LoginScreen({ navigation }: LoginScreenProps) {
  const theme = useTheme();
  const { t } = useTranslation();
  const language = useLocale();
  const [countryCode, setCountryCode] = useState<CountryCode>(DEFAULT_COUNTRY);
  const [input, setInput] = useState('');
  const [showError, setShowError] = useState(false);
  const [pickerOpen, setPickerOpen] = useState(false);
  const webClientId = useGoogleWebClientId();
  const completeSignIn = useCompleteSignIn(navigation);
  const apiErrorMessage = useApiErrorMessage();
  const [googleBusy, setGoogleBusy] = useState(false);
  const [googleError, setGoogleError] = useState<string | null>(null);
  const dispatch = useAppDispatch();
  const errorText = useErrorMessage();
  // Why the person is back here without having asked (5.13, 5.14).
  const notice = useAppSelector((state) => state.session.notice);

  // The picker's country always exists in the list: the fallback keeps the type honest.
  const country = useMemo(
    () => toCountry(countryCode, language) ?? toCountry(DEFAULT_COUNTRY, language)!,
    [countryCode, language],
  );
  const result: PhoneInputResult = parseLocalNumber(input, countryCode);

  const errorMessage = (() => {
    if (!showError) return undefined;
    if (result.status === 'empty') return t('login.errorEmpty');
    // A valid number of a country that cannot receive the code yet (5.14).
    if (result.status === 'valid') {
      return canReceiveSms(result.country) ? undefined : t('login.errorDrcOnly');
    }
    if (result.reason === 'tooShort') return t('login.errorTooShort');
    if (result.reason === 'tooLong') return t('login.errorTooLong');
    return t('login.errorInvalid', { country: country.name });
  })();

  const continueWithPhone = () => {
    dispatch(noticeDismissed());
    setShowError(true);
    if (result.status !== 'valid') return;
    if (!canReceiveSms(result.country)) return;
    // A number typed with its own `+code` moves the picker to that country.
    if (result.country !== countryCode) setCountryCode(result.country);
    navigation.navigate('OtpVerification', { phone: result.e164 });
  };

  const continueWithGoogle = async () => {
    dispatch(noticeDismissed());
    setGoogleError(null);
    setGoogleBusy(true);
    try {
      // `false`: the dialog was closed. Nothing to say.
      if (await signInWithGoogle(webClientId)) await completeSignIn();
    } catch (error) {
      const key = googleErrorKey(error);
      setGoogleError(key ? t(`login.${key}`) : apiErrorMessage(error));
    } finally {
      setGoogleBusy(false);
    }
  };

  return (
    <AuthScreenLayout art={<AuthArt kind="login" />}>
      <AppText variant="title" align="center" accessibilityRole="header">
        {t('login.title')}
      </AppText>
      {notice ? (
        <AppText testID="login-notice" color="danger" align="center" accessibilityRole="alert">
          {errorText(notice === 'accountDeleted' ? 'ACCOUNT_DELETED' : 'UNAUTHENTICATED')}
        </AppText>
      ) : null}
      <PhoneField
        label={t('login.phoneLabel')}
        placeholder={t('login.phonePlaceholder')}
        value={input}
        onChangeText={(text) => setInput(sanitizePhoneInput(text))}
        onBlur={() => {
          if (input.trim().length > 0) setShowError(true);
        }}
        error={errorMessage}
        country={country}
        countryAccessibilityLabel={t('login.countryButton', {
          country: country.name,
          code: country.dialCode,
        })}
        onCountryPress={() => setPickerOpen(true)}
      />
      <View style={{ gap: theme.spacing.md }}>
        <Button
          testID="login-phone-continue"
          title={t('login.continueWithPhone')}
          disabled={googleBusy}
          onPress={continueWithPhone}
        />
        <Button
          testID="login-google"
          variant="outline"
          title={t('login.continueWithGoogle')}
          loading={googleBusy}
          loadingAccessibilityLabel={t('common.loading')}
          icon={
            <Image
              source={GOOGLE_MARK}
              accessibilityIgnoresInvertColors
              style={{ width: theme.sizes.googleMark, height: theme.sizes.googleMark }}
            />
          }
          onPress={continueWithGoogle}
        />
        {googleError ? (
          <AppText
            testID="login-google-error"
            variant="caption"
            color="danger"
            align="center"
            accessibilityRole="alert"
          >
            {googleError}
          </AppText>
        ) : null}
      </View>
      <CountryPicker
        visible={pickerOpen}
        selected={countryCode}
        onSelect={(code) => {
          setCountryCode(code);
          setPickerOpen(false);
        }}
        onClose={() => setPickerOpen(false)}
      />
    </AuthScreenLayout>
  );
}
