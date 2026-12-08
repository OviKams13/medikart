/**
 * Feature `auth`: Sign-in, OTP, Google and email login, profile completion (report §6).
 * Its screens, hooks, API calls and state live in this folder; other features import it only
 * through this file.
 */
export {
  OnboardingScreen,
  LoginScreen,
  OtpVerificationScreen,
  ProfileCompletionScreen,
} from './screens';
export { getFirebaseProjectId } from './firebase';
