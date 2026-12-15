import { createAppStore } from './store';
import {
  consentAccepted,
  deviceStateReset,
  onboardingCompleted,
  type PersistedDeviceState,
} from './deviceSlice';
import {
  attachPersistence,
  DEVICE_STATE_KEY,
  DEVICE_STATE_VERSION,
  readDeviceState,
  writeDeviceState,
  type StorageLike,
} from './persistence';
import { memoryStorage } from './testStorage';

const CONSENT = { version: 1, acceptedAt: '2026-12-15T10:00:00Z' };
const flush = () => new Promise((resolve) => setTimeout(resolve, 0));

describe('readDeviceState: anything unreadable counts as "not done yet"', () => {
  const none: PersistedDeviceState = { onboardingSeen: false, consent: null };

  test('nothing stored', () => {
    expect(readDeviceState(null)).toEqual(none);
  });

  test('round trip', () => {
    const state: PersistedDeviceState = { onboardingSeen: true, consent: CONSENT };
    expect(readDeviceState(writeDeviceState(state))).toEqual(state);
  });

  test.each([
    ['not JSON', '{oops'],
    ['not an object', '42'],
    ['null', 'null'],
    ['another stored version', JSON.stringify({ version: 99, onboardingSeen: true })],
    ['no version', JSON.stringify({ onboardingSeen: true })],
  ])('%s', (_name, raw) => {
    expect(readDeviceState(raw)).toEqual(none);
  });

  test('only a real boolean true counts as "seen"', () => {
    const raw = (onboardingSeen: unknown) =>
      JSON.stringify({ version: DEVICE_STATE_VERSION, onboardingSeen });
    expect(readDeviceState(raw('true')).onboardingSeen).toBe(false);
    expect(readDeviceState(raw(1)).onboardingSeen).toBe(false);
    expect(readDeviceState(raw(true)).onboardingSeen).toBe(true);
  });

  test('a damaged consent is dropped, the rest is kept', () => {
    for (const consent of [
      'yes',
      { version: '1', acceptedAt: 'x' },
      { version: 1.5, acceptedAt: 'x' },
      { version: 1 },
      { version: 1, acceptedAt: '' },
    ]) {
      const raw = JSON.stringify({ version: DEVICE_STATE_VERSION, onboardingSeen: true, consent });
      expect(readDeviceState(raw)).toEqual({ onboardingSeen: true, consent: null });
    }
  });
});

describe('attachPersistence', () => {
  test('loads the saved state and marks the store hydrated', async () => {
    const store = createAppStore();
    await attachPersistence(store, memoryStorage({ onboardingSeen: true, consent: CONSENT }));
    expect(store.getState().device).toEqual({
      hydrated: true,
      onboardingSeen: true,
      consent: CONSENT,
    });
  });

  test('an empty storage is a first launch, and loading writes nothing', async () => {
    const storage = memoryStorage();
    const store = createAppStore();
    await attachPersistence(store, storage);
    await flush();
    expect(store.getState().device).toEqual({
      hydrated: true,
      onboardingSeen: false,
      consent: null,
    });
    expect(storage.values.size).toBe(0);
  });

  test('every change is saved, so a restart finds it (the "already seen" flag survives)', async () => {
    const storage = memoryStorage();
    const first = createAppStore();
    await attachPersistence(first, storage);
    first.dispatch(onboardingCompleted());
    first.dispatch(consentAccepted(CONSENT));
    await flush();

    // A new launch: a new store reads the same storage.
    const second = createAppStore();
    await attachPersistence(second, storage);
    expect(second.getState().device).toEqual({
      hydrated: true,
      onboardingSeen: true,
      consent: CONSENT,
    });
  });

  test('the development reset is saved too', async () => {
    const storage = memoryStorage({ onboardingSeen: true, consent: CONSENT });
    const store = createAppStore();
    await attachPersistence(store, storage);
    store.dispatch(deviceStateReset());
    await flush();
    expect(readDeviceState(storage.values.get(DEVICE_STATE_KEY) ?? null)).toEqual({
      onboardingSeen: false,
      consent: null,
    });
  });

  test('nothing is written before the saved state is loaded (defaults never overwrite it)', async () => {
    let release!: (value: string | null) => void;
    const saved = writeDeviceState({ onboardingSeen: true, consent: CONSENT });
    const writes: string[] = [];
    const slow: StorageLike = {
      getItem: () => new Promise((resolve) => (release = resolve)),
      setItem: async (_key, value) => {
        writes.push(value);
      },
      removeItem: async () => undefined,
    };
    const store = createAppStore();
    const loading = attachPersistence(store, slow);
    store.dispatch(onboardingCompleted()); // some change while the read is still pending
    await flush();
    expect(writes).toEqual([]);
    release(saved);
    await loading;
    expect(store.getState().device.hydrated).toBe(true);
    expect(store.getState().device.consent).toEqual(CONSENT);
  });

  test('a storage that cannot be read starts as a first launch; one that cannot be written does not crash', async () => {
    const broken: StorageLike = {
      getItem: async () => {
        throw new Error('disk');
      },
      setItem: async () => {
        throw new Error('disk');
      },
      removeItem: async () => undefined,
    };
    const store = createAppStore();
    await attachPersistence(store, broken);
    expect(store.getState().device).toEqual({
      hydrated: true,
      onboardingSeen: false,
      consent: null,
    });
    store.dispatch(onboardingCompleted());
    await flush();
    expect(store.getState().device.onboardingSeen).toBe(true); // kept in memory for this launch
  });

  test('writes keep the order of the changes', async () => {
    const written: PersistedDeviceState[] = [];
    const storage: StorageLike = {
      getItem: async () => null,
      setItem: async (_key, value) => {
        await new Promise((resolve) => setTimeout(resolve, written.length === 0 ? 10 : 0));
        written.push(readDeviceState(value));
      },
      removeItem: async () => undefined,
    };
    const store = createAppStore();
    await attachPersistence(store, storage);
    store.dispatch(onboardingCompleted());
    store.dispatch(consentAccepted(CONSENT));
    await new Promise((resolve) => setTimeout(resolve, 40));
    expect(written).toEqual([
      { onboardingSeen: true, consent: null },
      { onboardingSeen: true, consent: CONSENT },
    ]);
  });
});
