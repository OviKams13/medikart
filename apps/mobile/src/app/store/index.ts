export { clockOffsetMeasured, type ClockState } from './clockSlice';
export { useAppDispatch, useAppSelector } from './hooks';
export {
  loggedOut,
  noticeDismissed,
  sessionEnded,
  sessionStatusChanged,
  type SessionNotice,
  type SessionState,
  type SessionStatus,
} from './sessionSlice';
export { createAppStore, type AppDispatch, type AppStore, type RootState } from './store';
export {
  consentAccepted,
  deviceStateHydrated,
  deviceStateReset,
  onboardingCompleted,
  type ConsentRecord,
  type DeviceState,
  type PersistedDeviceState,
} from './deviceSlice';
export {
  MAX_RECENT_SEARCHES,
  recentSearchesCleared,
  searchSubmitted,
  type SearchState,
} from './searchSlice';
export { attachRecentSearches, RECENT_SEARCHES_KEY } from './searchPersistence';
export {
  attachPersistence,
  DEVICE_STATE_KEY,
  readDeviceState,
  type StorageLike,
} from './persistence';
