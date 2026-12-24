/**
 * Feature `auth`: Sign-in, OTP, Google and email login, profile completion (report §6).
 * Its screens, hooks, API calls and state live in this folder; other features import it only
 * through this file.
 */
export { ConsentScreen } from './ConsentScreen';
export { CONSENT_VERSION, hasValidConsent, resolvePrivacyPolicyUrl } from './consent';
export { LoginScreen } from './LoginScreen';
export { OnboardingScreen } from './OnboardingScreen';
export { fetchMyAccount } from './account';
export { DEFAULT_COUNTRY, parseLocalNumber, type PhoneInputResult } from './phone';
export { OtpVerificationScreen } from './OtpVerificationScreen';
export { ProfileCompletionScreen } from './ProfileCompletionScreen';
export { getFirebaseProjectId } from './firebase';
export { GoogleWebClientIdContext } from './googleConfig';
export { restoreAuthSession, RESTORE_DEADLINE_MS } from './session';
export { useAuthWatch, useLogout } from './useLogout';
export { signOutEverywhere } from './firebase';
