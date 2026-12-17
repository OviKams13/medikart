import type { ApiClient } from '../../api';
import { restoreAuthSession } from '../../auth';
import type { SessionStatus } from '../store';

/**
 * Restores the user's session at launch and says where they stand (report EF-07, plan 5.13): the
 * Firebase session kept on the device, confirmed by the server (`GET /users/me`). The rules are in
 * `restoreAuthSession` (feature `auth`).
 */
export function restoreSession(client: ApiClient): Promise<Exclude<SessionStatus, 'restoring'>> {
  return restoreAuthSession(client);
}
