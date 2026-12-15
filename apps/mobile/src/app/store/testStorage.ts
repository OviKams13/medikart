import { DEVICE_STATE_KEY, writeDeviceState, type StorageLike } from './persistence';
import type { PersistedDeviceState } from './deviceSlice';

/** Test helper: an in-memory device storage, optionally holding a saved device state. Not used by the app. */
export function memoryStorage(saved?: PersistedDeviceState): StorageLike & {
  values: Map<string, string>;
} {
  const values = new Map<string, string>();
  if (saved) values.set(DEVICE_STATE_KEY, writeDeviceState(saved));
  return {
    values,
    getItem: async (key) => values.get(key) ?? null,
    setItem: async (key, value) => {
      values.set(key, value);
    },
    removeItem: async (key) => {
      values.delete(key);
    },
  };
}
