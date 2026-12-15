/**
 * Feature `auth`: Sign-in, OTP, Google and email login, profile completion (report §6).
 * Its screens, hooks, API calls and state live in this folder; other features import it only
 * through this file.
 */
export { ConsentScreen } from './ConsentScreen';
export { CONSENT_VERSION, hasValidConsent, resolvePrivacyPolicyUrl } from './consent';
export { LoginScreen } from './LoginScreen';
export { OnboardingScreen } from './OnboardingScreen';
export { DEFAULT_COUNTRY, parseLocalNumber, type PhoneInputResult } from './phone';
export { OtpVerificationScreen, ProfileCompletionScreen } from './screens';
export { getFirebaseProjectId } from './firebase';
