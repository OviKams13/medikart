import { ApiClientError, type ApiClient } from '../api';
import { fetchMyAccount } from './account';
import { signOutEverywhere, waitForFirebaseUser } from './firebase';

/** How long the splash waits for the server to confirm the account. */
export const RESTORE_DEADLINE_MS = 4000;

export type RestoredSession = 'signedIn' | 'signedOut';

/**
 * Restores the session at launch (report EF-07, plan 5.13). Firebase keeps the person on the
 * device; the server says whether the account is still valid.
 *
 * - Nobody in Firebase: signed out.
 * - A completed account: signed in.
 * - No account, or a profile never completed: the person has to go through the login again (the
 *   Firebase session is dropped; the number is verified again).
 * - Deleted account, or a token the server keeps refusing: signed out. The HTTP client has already
 *   signed Firebase out and recorded the reason (`onSessionEnded`, 5.13/5.14).
 * - Anything else (no network, 500, timeout, no answer within the deadline): **signed in**. A
 *   server that cannot answer is not a reason to sign anyone out (decision of 5.4). If that late
 *   answer turns out to be a 401 or a deleted account, the client signs the person out then.
 */
export async function restoreAuthSession(
  client: ApiClient,
  deadlineMs: number = RESTORE_DEADLINE_MS,
): Promise<RestoredSession> {
  if (!(await waitForFirebaseUser())) return 'signedOut';

  let timer: ReturnType<typeof setTimeout> | undefined;
  const noAnswer = new Promise<'no-answer'>((resolve) => {
    timer = setTimeout(() => resolve('no-answer'), deadlineMs);
  });
  try {
    const answer = await Promise.race([fetchMyAccount(client), noAnswer]);
    if (answer === 'no-answer') return 'signedIn';
    if (answer?.profileCompleted) return 'signedIn';
    await signOutEverywhere();
    return 'signedOut';
  } catch (error) {
    if (
      error instanceof ApiClientError &&
      (error.status === 401 || error.code === 'ACCOUNT_DELETED')
    ) {
      return 'signedOut';
    }
    return 'signedIn';
  } finally {
    clearTimeout(timer);
  }
}
