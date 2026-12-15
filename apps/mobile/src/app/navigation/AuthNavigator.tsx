import { createNativeStackNavigator } from '@react-navigation/native-stack';
import {
  ConsentScreen,
  hasValidConsent,
  LoginScreen,
  OnboardingScreen,
  OtpVerificationScreen,
  ProfileCompletionScreen,
} from '../../auth';
import { useAppSelector } from '../store';
import type { AuthStackParamList } from './types';

const Stack = createNativeStackNavigator<AuthStackParamList>();

/**
 * Onboarding -> Consent -> Login -> OTP -> Profile completion (report §7.1, EF-02, EF-29).
 * The first two are shown once each, so which one comes first is decided by what the device has
 * saved (5.7, 5.8), not by manual navigation: finishing a step changes the state and the next
 * screen takes its place. Once both are done they no longer exist, so Back can never return to them.
 * The navigator is only rendered after the splash, when the saved state is loaded.
 */
export function AuthNavigator() {
  const onboardingSeen = useAppSelector((state) => state.device.onboardingSeen);
  const consented = useAppSelector((state) => hasValidConsent(state.device.consent));
  return (
    <Stack.Navigator screenOptions={{ headerShown: false }}>
      {!onboardingSeen ? (
        <Stack.Screen name="Onboarding" component={OnboardingScreen} />
      ) : !consented ? (
        <Stack.Screen name="Consent" component={ConsentScreen} />
      ) : (
        <>
          <Stack.Screen name="Login" component={LoginScreen} />
          <Stack.Screen name="OtpVerification" component={OtpVerificationScreen} />
          <Stack.Screen name="ProfileCompletion" component={ProfileCompletionScreen} />
        </>
      )}
    </Stack.Navigator>
  );
}
