// Native modules that do not exist in jest (4.19, 4.20).
jest.mock(
  'react-native-safe-area-context',
  () => require('react-native-safe-area-context/jest/mock').default,
);
// The phone language is chosen by each test through this mock.
jest.mock('react-native-localize', () => ({
  findBestLanguageTag: jest.fn(() => undefined),
  getTimeZone: jest.fn(() => 'Africa/Lubumbashi'),
}));
// Firebase (5.1, 5.2): no native Firebase in jest. The project id is a test value; the auth
// functions used by the login (5.4 to 5.14) exist as mocks that each test can program.
jest.mock('@react-native-firebase/app', () => ({
  getApp: jest.fn(() => ({ name: '[DEFAULT]', options: { projectId: 'medikart-test' } })),
}));
jest.mock('@react-native-firebase/auth', () => ({
  getAuth: jest.fn(() => ({ currentUser: null })),
  // Answers at once, like Firebase does with the person it restored: by default, nobody.
  onAuthStateChanged: jest.fn((auth, listener) => {
    listener?.(auth?.currentUser ?? null);
    return jest.fn();
  }),
  onIdTokenChanged: jest.fn(() => jest.fn()),
  signInWithPhoneNumber: jest.fn(() => Promise.resolve({ verificationId: 'test-verification' })),
  verifyPhoneNumber: jest.fn(() => ({ on: jest.fn() })),
  signInWithCredential: jest.fn(() => Promise.resolve({})),
  PhoneAuthProvider: {
    credential: jest.fn((verificationId, code) => ({ providerId: 'phone', verificationId, code })),
  },
  signOut: jest.fn(() => Promise.resolve()),
  getIdToken: jest.fn(() => Promise.resolve('test-id-token')),
  GoogleAuthProvider: { credential: jest.fn((idToken) => ({ providerId: 'google.com', idToken })) },
}));
// Google Sign-In (5.1): its own jest mock is loaded from jest.config.js (setupFiles).
// Device storage (5.7): AsyncStorage's native module does not exist in jest. Each call gives a new,
// empty in-memory storage, so no test sees what another one stored.
jest.mock('@react-native-async-storage/async-storage', () => ({
  createAsyncStorage: jest.fn(() => {
    const memory = new Map();
    return {
      getItem: jest.fn(async (key) => (memory.has(key) ? memory.get(key) : null)),
      setItem: jest.fn(async (key, value) => {
        memory.set(key, value);
      }),
      removeItem: jest.fn(async (key) => {
        memory.delete(key);
      }),
    };
  }),
}));
// The native splash (4.24): nothing to hide in jest.
jest.mock('react-native-bootsplash', () => ({
  __esModule: true,
  default: { hide: jest.fn(() => Promise.resolve()), isVisible: jest.fn(() => false) },
}));
