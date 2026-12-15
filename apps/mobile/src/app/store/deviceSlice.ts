import { createSlice, type PayloadAction } from '@reduxjs/toolkit';

/**
 * The patient's consent to the privacy policy, as kept on the device (5.8). `version` is the
 * version of the consent text the patient accepted: a new version asks again.
 */
export type ConsentRecord = {
  version: number;
  /** API instant (UTC, ISO) read from the corrected clock when the patient accepted. */
  acceptedAt: string;
};

/** What survives a restart (see `persistence.ts`). Everything else in the store is rebuilt. */
export type PersistedDeviceState = {
  onboardingSeen: boolean;
  consent: ConsentRecord | null;
};

/** Device-level facts: the first persisted items of the app (5.7, 5.8). */
export type DeviceState = PersistedDeviceState & {
  /** The persisted values have been read (or found missing). Nothing depends on them before. */
  hydrated: boolean;
};

export const initialDeviceState: DeviceState = {
  hydrated: false,
  onboardingSeen: false,
  consent: null,
};

export const deviceSlice = createSlice({
  name: 'device',
  initialState: initialDeviceState,
  reducers: {
    deviceStateHydrated(_state, action: PayloadAction<PersistedDeviceState>) {
      return { ...action.payload, hydrated: true };
    },
    onboardingCompleted(state) {
      state.onboardingSeen = true;
    },
    consentAccepted(state, action: PayloadAction<ConsentRecord>) {
      state.consent = action.payload;
    },
    /** Development menu only: show the first-launch screens again. */
    deviceStateReset(state) {
      state.onboardingSeen = false;
      state.consent = null;
    },
  },
});

export const { deviceStateHydrated, onboardingCompleted, consentAccepted, deviceStateReset } =
  deviceSlice.actions;
