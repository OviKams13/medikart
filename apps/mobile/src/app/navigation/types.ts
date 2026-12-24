import type { NavigatorScreenParams } from '@react-navigation/native';
import type { SessionStatus } from '../store';

/**
 * Typed routes (4.21). Navigation tree of report §7.1:
 *   Root: Splash | Auth | App (chosen by the session state only) | DevGallery (development builds)
 *         Update replaces all of them while the installed version is below the minimum (4.25)
 *   Auth: Onboarding -> Consent -> Login -> OTP -> Profile completion
 *         (Onboarding and Consent only until done once, then never again: see AuthNavigator)
 *   App:  Tabs (Home, Appointments, Settings, Profile) + Search, Doctors, Doctor profile,
 *         Booking 1, Booking 2, Appointment detail, Voice call, Notifications
 * Identifiers are strings (ObjectId, report §10.1).
 */
export type AuthStackParamList = {
  Onboarding: undefined;
  Consent: undefined;
  Login: undefined;
  /** `phone`: the number normalized to E.164 by the login screen (5.9). */
  OtpVerification: { phone: string };
  ProfileCompletion: undefined;
};

export type TabParamList = {
  Home: undefined;
  Appointments: undefined;
  Settings: undefined;
  Profile: undefined;
};

export type AppStackParamList = {
  Tabs: NavigatorScreenParams<TabParamList> | undefined;
  Search: undefined;
  /** `symptomCode`: the chip selected on the home screen (6.10), if any. */
  Doctors: { symptomCode?: string } | undefined;
  DoctorProfile: { doctorId: string };
  BookingStep1: { doctorId: string };
  BookingStep2: { doctorId: string };
  AppointmentDetail: { appointmentId: string };
  VoiceCall: { appointmentId: string };
  Notifications: undefined;
};

export type RootStackParamList = {
  Splash: undefined;
  Update: undefined;
  Auth: NavigatorScreenParams<AuthStackParamList> | undefined;
  App: NavigatorScreenParams<AppStackParamList> | undefined;
  DevGallery: undefined;
};

export type { SessionStatus };

declare global {
  namespace ReactNavigation {
    // Makes `useNavigation()`, `navigate()` and `Link` check route names and params everywhere.
    interface RootParamList extends RootStackParamList {}
  }
}
