import { configureStore } from '@reduxjs/toolkit';
import { clockSlice } from './clockSlice';
import { deviceSlice } from './deviceSlice';
import { searchSlice } from './searchSlice';
import { sessionSlice } from './sessionSlice';

/**
 * The app state (Redux Toolkit, report §13 / D1.1-37): local state only. Server data lives in
 * React Query. Persisted: the `device` slice (5.7: onboarding seen, 5.8: consent), by
 * `persistence.ts`, and the recent searches (6.11), by `searchPersistence.ts`; the report's other
 * persisted items (draft, preferences...) arrive with their features. The clock offset is measured again each launch.
 */
export function createAppStore() {
  return configureStore({
    reducer: {
      session: sessionSlice.reducer,
      clock: clockSlice.reducer,
      device: deviceSlice.reducer,
      search: searchSlice.reducer,
    },
  });
}

export type AppStore = ReturnType<typeof createAppStore>;
export type RootState = ReturnType<AppStore['getState']>;
export type AppDispatch = AppStore['dispatch'];
