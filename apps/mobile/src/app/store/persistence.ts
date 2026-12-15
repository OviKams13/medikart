import type { Store } from '@reduxjs/toolkit';
import { deviceStateHydrated, type ConsentRecord, type PersistedDeviceState } from './deviceSlice';

/** The three operations used on the device storage (AsyncStorage provides them). */
export type StorageLike = {
  getItem(key: string): Promise<string | null>;
  setItem(key: string, value: string): Promise<void>;
  removeItem(key: string): Promise<void>;
};

/** One key for the whole persisted state: one read at startup, one write per change. */
export const DEVICE_STATE_KEY = 'device-state';

/** Bump it, and add a migration in `readDeviceState`, if the stored shape ever changes. */
export const DEVICE_STATE_VERSION = 1;

export const emptyPersistedState: PersistedDeviceState = { onboardingSeen: false, consent: null };

function readConsent(value: unknown): ConsentRecord | null {
  if (typeof value !== 'object' || value === null) return null;
  const { version, acceptedAt } = value as Record<string, unknown>;
  if (typeof version !== 'number' || !Number.isInteger(version)) return null;
  if (typeof acceptedAt !== 'string' || acceptedAt.length === 0) return null;
  return { version, acceptedAt };
}

/** Reads what was stored. Anything missing, unreadable or of another shape counts as "not done". */
export function readDeviceState(raw: string | null): PersistedDeviceState {
  if (raw === null) return emptyPersistedState;
  try {
    const parsed: unknown = JSON.parse(raw);
    if (typeof parsed !== 'object' || parsed === null) return emptyPersistedState;
    const record = parsed as Record<string, unknown>;
    if (record.version !== DEVICE_STATE_VERSION) return emptyPersistedState;
    return {
      onboardingSeen: record.onboardingSeen === true,
      consent: readConsent(record.consent),
    };
  } catch {
    return emptyPersistedState;
  }
}

export function writeDeviceState(state: PersistedDeviceState): string {
  return JSON.stringify({ version: DEVICE_STATE_VERSION, ...state });
}

type DeviceStore = Store<{ device: PersistedDeviceState & { hydrated: boolean } }>;

/**
 * Loads the persisted device state into the store, then saves every later change.
 *
 * Why not redux-persist: see the 5.7 notes. Only the two fields of `PersistedDeviceState` are
 * stored, so a failed read means "first launch" and a failed write means "asked again next time":
 * neither can block the app, and neither is reported to the user. Nothing here is logged: the
 * values are about the patient.
 *
 * Returns the promise of the first load (the store is `hydrated` once it resolves).
 */
export function attachPersistence(store: DeviceStore, storage: StorageLike): Promise<void> {
  let lastSaved: PersistedDeviceState | null = null;
  let queue: Promise<void> = Promise.resolve();

  store.subscribe(() => {
    const { hydrated, onboardingSeen, consent } = store.getState().device;
    if (!hydrated) return; // never overwrite what is stored with the not-yet-loaded defaults
    if (lastSaved && lastSaved.onboardingSeen === onboardingSeen && lastSaved.consent === consent) {
      return;
    }
    lastSaved = { onboardingSeen, consent };
    const value = writeDeviceState(lastSaved);
    // One write after the other, in the order of the changes.
    queue = queue.then(() => storage.setItem(DEVICE_STATE_KEY, value)).catch(() => undefined);
  });

  return storage
    .getItem(DEVICE_STATE_KEY)
    .then(readDeviceState, () => emptyPersistedState)
    .then((loaded) => {
      lastSaved = loaded;
      store.dispatch(deviceStateHydrated(loaded));
    });
}
