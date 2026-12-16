import {
  AxiosError,
  AxiosHeaders,
  type AxiosAdapter,
  type InternalAxiosRequestConfig,
} from 'axios';

/** Test helper: a fake `/users/me`, answering by method and path. Not used by the app. */
export type Reply = { status: number; data?: unknown } | 'offline';

export const NO_ACCOUNT: Reply = {
  status: 403,
  data: { code: 'FORBIDDEN', message: 'No account', details: [], traceId: 'a'.repeat(32) },
};
export const ACCOUNT: Reply = { status: 200, data: { id: '1', profileCompleted: true } };
/** An account whose name was never saved. */
export const INCOMPLETE: Reply = { status: 200, data: { id: '1', profileCompleted: false } };
export const CREATED: Reply = { status: 201, data: { id: '1', profileCompleted: false } };

export type FakeServer = AxiosAdapter & { calls: string[]; bodies: unknown[] };

/** `routes['GET /users/me']` gives the replies in order; the last one repeats. */
export function fakeServer(routes: Record<string, Reply[]>): FakeServer {
  const calls: string[] = [];
  const bodies: unknown[] = [];
  const adapter: AxiosAdapter = async (config: InternalAxiosRequestConfig) => {
    const route = `${config.method?.toUpperCase()} ${config.url}`;
    calls.push(route);
    bodies.push(config.data === undefined ? undefined : JSON.parse(config.data));
    const replies = routes[route];
    const reply = replies && (replies.length > 1 ? replies.shift() : replies[0]);
    if (reply === undefined || reply === 'offline') {
      throw new AxiosError('Network Error', AxiosError.ERR_NETWORK, config);
    }
    const response = {
      data: reply.data,
      status: reply.status,
      statusText: String(reply.status),
      headers: new AxiosHeaders(),
      config,
      request: {},
    };
    if (reply.status >= 400) {
      throw new AxiosError('failed', AxiosError.ERR_BAD_RESPONSE, config, null, response);
    }
    return response;
  };
  return Object.assign(adapter, { calls, bodies });
}
