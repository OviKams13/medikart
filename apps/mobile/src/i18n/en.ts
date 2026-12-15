import { errorMessagesEn } from '@medikart/shared';

/**
 * English texts. This file defines the shape: `fr.ts` must have exactly the same keys
 * (type `Translation`), so a missing or extra key fails `yarn typecheck`.
 */
const errors = errorMessagesEn;

export const en = {
  common: {
    appName: 'Medikart',
    loading: 'Loading',
    retry: 'Try again',
    cancel: 'Cancel',
    ok: 'OK',
    search: 'Search',
  },
  // Used when the error code is unknown to the app (newer server) or the network fails.
  errorsFallback: {
    unknown: 'Something went wrong. Please try again.',
    network: 'No connection. Check your network and try again.',
  },
  errors,
  screens: {
    splash: 'Starting',
    onboarding: 'Welcome',
    login: 'Sign in',
    otp: 'Verification',
    profileCompletion: 'Your profile',
    home: 'Home',
    appointments: 'Appointments',
    settings: 'Settings',
    profile: 'Profile',
    search: 'Search',
    doctors: 'Doctors',
    doctorProfile: 'Doctor profile',
    booking1: 'Booking',
    booking2: 'Choose a time slot',
    appointmentDetail: 'Appointment details',
    voiceCall: 'Voice call',
    notifications: 'Notifications',
    update: 'Update required',
  },
  update: {
    title: 'Please update Medikart',
    message:
      'This version of the app is no longer supported. Update it to keep booking appointments.',
    messageNoLink:
      'This version of the app is no longer supported. The update is not available yet: please try again later.',
    store: 'Update the app',
    checkAgain: 'Check again',
    installed: 'Installed version',
    required: 'Required version',
    support: 'Need help? Write to {{email}}',
  },
  onboarding: {
    page1Title: 'Book a doctor',
    page1Body:
      'Choose a doctor and a time that suits you, and book your appointment in a few taps.',
    page2Title: 'Consult by voice call',
    page2Body:
      'Talk to your doctor by voice call at the time of your appointment, wherever you are.',
    getStarted: 'Get Started',
    pageIndicator: 'Page {{current}} of {{total}}',
  },
  // PLACEHOLDER TEXTS (5.8): the privacy and consent wording below is a working draft built from
  // the report (§6, §15). The final legal wording must come from Bebe; replace it here, nowhere else.
  consent: {
    title: 'Your privacy',
    intro:
      'To let you book and attend consultations, Medikart handles information about you, including information about your health. We treat it as sensitive.',
    point1: 'We collect only what the service needs.',
    point2: 'Your personal data does not appear in our technical logs.',
    point3: 'Voice calls are never recorded.',
    point4: 'You can delete your account from the app at any time.',
    policyLink: 'Read the privacy policy',
    policyUnavailable: 'The full privacy policy is not available yet.',
    linkError: 'The link could not be opened. Please try again later.',
    checkbox:
      'I have read the privacy policy and I agree that Medikart handles my data as described.',
    continue: 'Continue',
  },
  login: {
    title: 'Log in or sign up',
    phoneLabel: 'Phone number',
    phonePlaceholder: '812 345 678',
    countryButton: 'Country code: {{country}}, {{code}}. Change country',
    continueWithPhone: 'Continue with phone number',
    continueWithGoogle: 'Continue with Google',
    errorEmpty: 'Enter your phone number.',
    errorTooShort: 'This number is too short.',
    errorTooLong: 'This number is too long.',
    errorInvalid: 'This number is not valid for {{country}}.',
  },
  countryPicker: {
    title: 'Country code',
    search: 'Search a country or a code',
    empty: 'No country found.',
    close: 'Close',
  },
  dev: {
    menu: 'Dev',
    gallery: 'Component gallery',
    session: 'Simulated session',
    restoring: 'Restoring',
    signedOut: 'Signed out',
    signedIn: 'Signed in',
    resetDeviceState: 'Show onboarding and consent again',
  },
  gallery: {
    title: 'Component gallery',
    subtitle: 'Development only: theme and base components.',
    sectionColors: 'Colors',
    sectionTypography: 'Type scale',
    sectionButtons: 'Buttons',
    sectionInputs: 'Text input',
    sectionCards: 'Card and avatar',
    sectionChips: 'Chips',
    sectionLoader: 'Loader',
    sectionShared: 'Shared package',
    sectionLanguage: 'Language',
    sampleDisplay: 'Display',
    sampleTitle: 'Title',
    sampleHeading: 'Heading',
    sampleBody: 'Body text follows the phone font size.',
    sampleCaption: 'Caption',
    buttonPrimary: 'Primary',
    buttonSecondary: 'Secondary',
    buttonDanger: 'Danger',
    buttonDisabled: 'Disabled',
    buttonLoading: 'Loading',
    inputLabel: 'Full name',
    inputPlaceholder: 'Type here',
    inputError: 'This field is required.',
    cardTitle: 'Card title',
    cardText: 'Cards group related content on a white surface.',
    avatarLabel: 'Initials avatar',
    chipAll: 'All',
    chipOne: 'First',
    chipTwo: 'Second',
    loaderLabel: 'Loading content',
    timeLabel: 'Time computed by @medikart/shared (Lubumbashi)',
    errorLabel: 'Error code translated',
    languageLabel: 'Current language',
    sectionApi: 'API and server clock',
    apiConfigLabel: 'GET /app-config',
    apiMinimumVersion: 'Minimum version',
    apiClockOffset: 'Clock offset',
    apiClockUnmeasured: 'not measured yet',
    apiNow: 'Corrected time',
    apiRefresh: 'Call again',
    notSet: 'not set',
    sectionFirebase: 'Firebase',
    firebaseProject: 'Project',
  },
};

/** Every leaf of the English file becomes `string`: the shape the other languages must follow. */
type Strings<T> = { [K in keyof T]: T[K] extends string ? string : Strings<T[K]> };
export type Translation = Strings<typeof en>;
