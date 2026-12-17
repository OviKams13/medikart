import { useEffect, useRef, useState } from 'react';
import { useApiClient, useAppConfig } from '../../api';
import { sessionStatusChanged, useAppDispatch, useAppSelector, type SessionStatus } from '../store';
import { restoreSession } from './restoreSession';
import { INSTALLED_VERSION, isBelowMinimum } from './version';

/**
 * How long the splash waits for `/app-config`. Past this, the app continues without the answer
 * (the report does not say to block when the server cannot be reached): a patient with a bad
 * network is not stuck on the splash. The request keeps going, and if it later says the version
 * is too old, the Update screen takes over.
 */
export const APP_CONFIG_DEADLINE_MS = 4000;

export type Startup = {
  /** The installed version is below `minimumVersion`: the Update screen replaces everything. */
  updateRequired: boolean;
};

/**
 * Startup sequence (report EF-01): during the splash the app checks the minimum version, restores
 * the session and the persisted state (onboarding seen, consent). When all are done, the session leaves `restoring` and the root navigator
 * shows the first real screen. The handover happens once per launch.
 */
export function useStartup(installedVersion: string = INSTALLED_VERSION): Startup {
  const dispatch = useAppDispatch();
  const status = useAppSelector((state) => state.session.status);
  const hydrated = useAppSelector((state) => state.device.hydrated);
  const config = useAppConfig();
  const client = useApiClient();
  const [deadlinePassed, setDeadlinePassed] = useState(false);
  const [restored, setRestored] = useState<Exclude<SessionStatus, 'restoring'> | null>(null);
  const handedOver = useRef(false);

  useEffect(() => {
    const timer = setTimeout(() => setDeadlinePassed(true), APP_CONFIG_DEADLINE_MS);
    return () => clearTimeout(timer);
  }, []);

  useEffect(() => {
    let active = true;
    restoreSession(client).then((result) => {
      if (active) setRestored(result);
    });
    return () => {
      active = false;
    };
    // Once per launch: the client is created once with the services.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const configSettled = config.isSuccess || config.isError || deadlinePassed;

  useEffect(() => {
    if (handedOver.current || !configSettled || restored === null || !hydrated) return;
    handedOver.current = true;
    // Only leaves `restoring`: another status (set by the dev menu, or later by login) is kept.
    if (status === 'restoring') dispatch(sessionStatusChanged(restored));
  }, [configSettled, restored, hydrated, status, dispatch]);

  return {
    updateRequired:
      config.isSuccess && isBelowMinimum(installedVersion, config.data.minimumVersion),
  };
}
