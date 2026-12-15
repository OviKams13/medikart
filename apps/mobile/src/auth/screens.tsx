import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import type { AuthStackParamList } from '../app/navigation/types';
import { AppText, PlaceholderScreen } from '../components';
import { useTranslation } from '../i18n';

// Placeholders of the navigation tree (4.21): a translated title only, replaced by the real
// screens. Onboarding (5.7), consent (5.8) and login (5.9) have their own files.

/** 5.10 builds the real screen. For now it only shows the number received from the login. */
export function OtpVerificationScreen({
  route,
}: NativeStackScreenProps<AuthStackParamList, 'OtpVerification'>) {
  const { t } = useTranslation();
  return (
    <PlaceholderScreen title={t('screens.otp')}>
      <AppText testID="otp-phone" color="textSecondary">
        {route.params.phone}
      </AppText>
    </PlaceholderScreen>
  );
}

export function ProfileCompletionScreen() {
  const { t } = useTranslation();
  return <PlaceholderScreen title={t('screens.profileCompletion')} />;
}
