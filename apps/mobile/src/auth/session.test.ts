import * as firebaseAuth from '@react-native-firebase/auth';
import { GoogleSignin } from '@react-native-google-signin/google-signin';
import { createApiClient, type SessionEndReason } from '../api';
import { restoreAuthSession, RESTORE_DEADLINE_MS } from './session';
import { ACCOUNT, fakeServer, INCOMPLETE, NO_ACCOUNT, type Reply } from './testAccount';

const auth = jest.mocked(firebaseAuth);
const body = (code: string) => ({ code, message: 'x', details: [], traceId: 'a'.repeat(32) });

/** `person`: what Firebase restored from the device (nobody, or somebody). */
function setup(person: boolean, replies: Reply[], options: { fresh?: boolean } = {}) {
  auth.getAuth.mockReturnValue({ currentUser: person ? { uid: 'u' } : null } as never);
  auth.onAuthStateChanged.mockImplementation(((_a: unknown, listener: (u: unknown) => void) => {
    listener(person ? { uid: 'u' } : null);
    return jest.fn();
  }) as never);
  const server = fakeServer({ 'GET /users/me': replies });
  const ended: SessionEndReason[] = [];
  const client = createApiClient({
    baseUrl: 'http://x',
    adapter: server,
    getAuthToken: async (o) => (o?.forceRefresh && options.fresh === false ? null : 'token'),
    onSessionEnded: (reason) => ended.push(reason),
  });
  return { server, client, ended };
}

const googleSignOut = jest.spyOn(GoogleSignin, 'signOut');
beforeEach(() => jest.clearAllMocks());

describe('restoreAuthSession (5.13)', () => {
  test('nobody in Firebase: signed out, the server is not even asked', async () => {
    const { client, server } = setup(false, [ACCOUNT]);
    await expect(restoreAuthSession(client)).resolves.toBe('signedOut');
    expect(server.calls).toEqual([]);
  });

  test('a person with a completed account: signed in', async () => {
    const { client, server } = setup(true, [ACCOUNT]);
    await expect(restoreAuthSession(client)).resolves.toBe('signedIn');
    expect(server.calls).toEqual(['GET /users/me']);
    expect(auth.signOut).not.toHaveBeenCalled();
  });

  test('no account on the server, or a profile never completed: back to the login, Firebase signed out', async () => {
    for (const reply of [NO_ACCOUNT, INCOMPLETE]) {
      jest.clearAllMocks();
      const { client } = setup(true, [reply]);
      await expect(restoreAuthSession(client)).resolves.toBe('signedOut');
      expect(auth.signOut).toHaveBeenCalledTimes(1);
      expect(googleSignOut).toHaveBeenCalledTimes(1);
    }
  });

  test('a deleted account: signed out, with its reason', async () => {
    const { client, ended } = setup(true, [{ status: 403, data: body('ACCOUNT_DELETED') }]);
    await expect(restoreAuthSession(client)).resolves.toBe('signedOut');
    expect(ended).toEqual(['accountDeleted']);
  });

  test('a token the server keeps refusing: signed out, with its reason, after one retry', async () => {
    const { client, ended, server } = setup(true, [{ status: 401, data: body('UNAUTHENTICATED') }]);
    await expect(restoreAuthSession(client)).resolves.toBe('signedOut');
    expect(server.calls).toEqual(['GET /users/me', 'GET /users/me']);
    expect(ended).toEqual(['sessionExpired']);
  });

  test('a stale token that the refresh fixes: signed in', async () => {
    const { client, ended } = setup(true, [
      { status: 401, data: body('UNAUTHENTICATED') },
      ACCOUNT,
    ]);
    await expect(restoreAuthSession(client)).resolves.toBe('signedIn');
    expect(ended).toEqual([]);
  });

  test.each([
    ['a server error', { status: 500, data: body('INTERNAL_ERROR') }],
    ['an unreachable server', 'offline' as const],
    ['a gateway page', { status: 502, data: '<html>' }],
  ])('%s never signs the person out', async (_name, reply) => {
    const { client, ended } = setup(true, [reply]);
    await expect(restoreAuthSession(client)).resolves.toBe('signedIn');
    expect(ended).toEqual([]);
    expect(auth.signOut).not.toHaveBeenCalled();
  });

  test('a server that does not answer in time lets the person in; a late deleted-account answer still signs out', async () => {
    jest.useFakeTimers();
    try {
      auth.getAuth.mockReturnValue({ currentUser: { uid: 'u' } } as never);
      auth.onAuthStateChanged.mockImplementation(((_a: unknown, l: (u: unknown) => void) => {
        l({ uid: 'u' });
        return jest.fn();
      }) as never);
      const ended: SessionEndReason[] = [];
      let answer!: () => void;
      const slow = new Promise<void>((resolve) => (answer = resolve));
      const client = createApiClient({
        baseUrl: 'http://x',
        getAuthToken: async () => 'token',
        onSessionEnded: (reason) => ended.push(reason),
        adapter: async (config) => {
          await slow;
          const { AxiosError, AxiosHeaders } = jest.requireActual('axios');
          const response = {
            data: body('ACCOUNT_DELETED'),
            status: 403,
            statusText: '403',
            headers: new AxiosHeaders(),
            config,
            request: {},
          };
          throw new AxiosError('failed', AxiosError.ERR_BAD_RESPONSE, config, null, response);
        },
      });
      const result = restoreAuthSession(client);
      await jest.advanceTimersByTimeAsync(RESTORE_DEADLINE_MS + 1);
      await expect(result).resolves.toBe('signedIn');
      expect(ended).toEqual([]);

      answer();
      await jest.advanceTimersByTimeAsync(10);
      expect(ended).toEqual(['accountDeleted']);
    } finally {
      jest.useRealTimers();
    }
  });
});
