import { Provider } from 'react-redux';
import { act, create } from 'react-test-renderer';
import {
  clockOffsetMeasured,
  consentAccepted,
  deviceStateHydrated,
  deviceStateReset,
  onboardingCompleted,
  sessionStatusChanged,
} from '.';
import { useAppDispatch, useAppSelector } from './hooks';
import { createAppStore } from './store';

describe('store', () => {
  test('starts restoring (the splash) with an unmeasured clock, and holds nothing else', () => {
    const state = createAppStore().getState();
    expect(state).toEqual({
      session: { status: 'restoring', notice: null },
      clock: { offsetMs: null },
      device: { hydrated: false, onboardingSeen: false, consent: null },
      search: { recent: [], hydrated: false, cleared: false },
    });
  });

  test('session status changes', () => {
    const store = createAppStore();
    store.dispatch(sessionStatusChanged('signedIn'));
    expect(store.getState().session.status).toBe('signedIn');
    store.dispatch(sessionStatusChanged('restoring'));
    expect(store.getState().session.status).toBe('restoring');
  });

  test('clock offset is recorded, positive or negative, and replaced by the next measure', () => {
    const store = createAppStore();
    store.dispatch(clockOffsetMeasured(30_400));
    expect(store.getState().clock.offsetMs).toBe(30_400);
    store.dispatch(clockOffsetMeasured(-60_000));
    expect(store.getState().clock.offsetMs).toBe(-60_000);
  });

  test('every store is independent (no shared global state)', () => {
    const a = createAppStore();
    const b = createAppStore();
    a.dispatch(sessionStatusChanged('signedIn'));
    expect(b.getState().session.status).toBe('restoring');
  });
});

describe('device state (5.7, 5.8)', () => {
  const consent = { version: 1, acceptedAt: '2026-12-15T10:00:00Z' };

  test('hydrating replaces the defaults and marks the state as loaded', () => {
    const store = createAppStore();
    store.dispatch(deviceStateHydrated({ onboardingSeen: true, consent }));
    expect(store.getState().device).toEqual({ hydrated: true, onboardingSeen: true, consent });
  });

  test('onboarding and consent are recorded independently', () => {
    const store = createAppStore();
    store.dispatch(onboardingCompleted());
    expect(store.getState().device).toMatchObject({ onboardingSeen: true, consent: null });
    store.dispatch(consentAccepted(consent));
    expect(store.getState().device.consent).toEqual(consent);
  });

  test('the development reset clears both and keeps the state hydrated', () => {
    const store = createAppStore();
    store.dispatch(deviceStateHydrated({ onboardingSeen: true, consent }));
    store.dispatch(deviceStateReset());
    expect(store.getState().device).toEqual({
      hydrated: true,
      onboardingSeen: false,
      consent: null,
    });
  });

  test('signing out never touches it (it describes the device, not the session)', () => {
    const store = createAppStore();
    store.dispatch(deviceStateHydrated({ onboardingSeen: true, consent }));
    store.dispatch(sessionStatusChanged('signedIn'));
    store.dispatch(sessionStatusChanged('signedOut'));
    expect(store.getState().device.consent).toEqual(consent);
  });
});

describe('typed hooks', () => {
  test('useAppSelector reads the state and useAppDispatch updates it, re-rendering the reader', async () => {
    const store = createAppStore();
    const seen: string[] = [];
    let dispatch!: ReturnType<typeof useAppDispatch>;
    function Reader() {
      seen.push(useAppSelector((state) => state.session.status));
      dispatch = useAppDispatch();
      return null;
    }
    await act(async () => {
      create(
        <Provider store={store}>
          <Reader />
        </Provider>,
      );
    });
    await act(async () => {
      dispatch(sessionStatusChanged('signedIn'));
    });
    expect(seen).toEqual(['restoring', 'signedIn']);
  });
});
