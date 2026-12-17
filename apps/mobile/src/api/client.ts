import axios, { type AxiosAdapter, type AxiosRequestConfig } from 'axios';
import { measureClockOffset } from './clock';
import { API_PREFIX } from './config';
import { ApiClientError, toApiClientError } from './errors';

/**
 * Gives the Firebase ID token to send as `Authorization: Bearer`, or nothing when nobody is signed
 * in. `forceRefresh` asks Firebase for a new token instead of the cached one (used once after a
 * 401, report §12). It throws `SessionLostError` when Firebase says the session is over (account
 * disabled, refresh token revoked), and any other error for a failure that may pass (no network).
 */
export type AuthTokenProvider = (options?: {
  forceRefresh?: boolean;
}) => Promise<string | null | undefined>;

/** The Firebase session cannot be used any more: the person has to sign in again. */
export class SessionLostError extends Error {
  constructor() {
    super('The sign-in session is over.');
    this.name = 'SessionLostError';
  }
}

/** Why the client ended the session (5.13, 5.14). Messages come from the matching error codes. */
export type SessionEndReason = 'sessionExpired' | 'accountDeleted';

export type ApiClientOptions = {
  /** Server address without path, e.g. `http://10.0.2.2:8080` (see `resolveApiBaseUrl`). */
  baseUrl: string;
  timeoutMs?: number;
  getAuthToken?: AuthTokenProvider;
  /**
   * Called when the person has to be signed out: a 401 that a forced token refresh and one retry
   * did not fix (5.13), or a deleted account (5.14). Never called for a 500, a timeout or a lost
   * connection: those keep the session (report EF-07, decision of 5.4).
   */
  onSessionEnded?: (reason: SessionEndReason) => void;
  /** Current app language, sent as `Accept-Language` (report §10.1). */
  getLanguage?: () => string;
  /** Called with a new clock offset (ms) measured from the `Date` header of a response. */
  onClockOffset?: (offsetMs: number) => void;
  /** Called for every failure, before it is thrown: logging (traceId) goes here. */
  onError?: (error: ApiClientError) => void;
  /** Phone clock in ms, replaceable in tests. */
  systemNowMs?: () => number;
  /** Replaces the network layer: tests give a fake one. */
  adapter?: AxiosAdapter;
};

export type RequestOptions = {
  params?: Record<string, string | number | boolean | undefined>;
  signal?: AbortSignal;
  headers?: Record<string, string>;
  /** `false` for the public routes (`/health`, `/app-config`): no token is added. Default: true. */
  authenticated?: boolean;
};

export type ApiClient = {
  get<T>(path: string, options?: RequestOptions): Promise<T>;
  post<T>(path: string, body?: unknown, options?: RequestOptions): Promise<T>;
  put<T>(path: string, body?: unknown, options?: RequestOptions): Promise<T>;
  patch<T>(path: string, body?: unknown, options?: RequestOptions): Promise<T>;
  delete<T>(path: string, options?: RequestOptions): Promise<T>;
};

export const DEFAULT_TIMEOUT_MS = 15_000;

/**
 * The one HTTP client of the app. Paths are relative to `/api/v1` (`/app-config`). Failures are
 * thrown as `ApiClientError`; the `Date` header of every answer (errors included) feeds the clock.
 */
export function createApiClient(options: ApiClientOptions): ApiClient {
  const systemNowMs = options.systemNowMs ?? Date.now;
  const instance = axios.create({
    baseURL: `${options.baseUrl}${API_PREFIX}`,
    timeout: options.timeoutMs ?? DEFAULT_TIMEOUT_MS,
    headers: { Accept: 'application/json' },
    adapter: options.adapter,
  });

  /** What the person sees when their session is over, as the single error format would say it. */
  const sessionLost = () =>
    new ApiClientError({
      kind: 'api',
      status: 401,
      apiError: {
        code: 'UNAUTHENTICATED',
        message: 'The session is over',
        details: [],
        traceId: '',
      },
    });

  async function request<T>(
    config: AxiosRequestConfig,
    requestOptions?: RequestOptions,
  ): Promise<T> {
    const authenticated = requestOptions?.authenticated !== false && !!options.getAuthToken;
    let tokenSent = false;
    try {
      return await attempt<T>(config, requestOptions, undefined, (sent) => (tokenSent = sent));
    } catch (caught) {
      if (!(caught instanceof ApiClientError)) throw caught;
      if (authenticated && tokenSent && caught.code === 'ACCOUNT_DELETED') {
        options.onSessionEnded?.('accountDeleted');
      }
      if (!(authenticated && tokenSent && caught.status === 401)) throw caught;
      // 401 with a token: Firebase may simply have a stale one. Ask for a new one, try once more.
      let fresh: string | null | undefined;
      try {
        fresh = await options.getAuthToken!({ forceRefresh: true });
      } catch (refreshError) {
        // The refresh itself failed. Session over, or no network: only the first signs out.
        if (refreshError instanceof SessionLostError) {
          options.onSessionEnded?.('sessionExpired');
          throw sessionLost();
        }
        throw new ApiClientError({ kind: 'network' });
      }
      if (!fresh) {
        options.onSessionEnded?.('sessionExpired');
        throw caught;
      }
      try {
        return await attempt<T>(config, requestOptions, fresh, () => undefined);
      } catch (second) {
        if (second instanceof ApiClientError) {
          if (second.status === 401) options.onSessionEnded?.('sessionExpired');
          if (second.code === 'ACCOUNT_DELETED') options.onSessionEnded?.('accountDeleted');
        }
        throw second;
      }
    }
  }

  /** One HTTP round trip. `token` replaces the provider's token (the retry after a 401). */
  async function attempt<T>(
    config: AxiosRequestConfig,
    requestOptions: RequestOptions | undefined,
    token: string | undefined,
    onTokenSent: (sent: boolean) => void,
  ): Promise<T> {
    const headers: Record<string, string> = { ...requestOptions?.headers };
    const language = options.getLanguage?.();
    if (language) headers['Accept-Language'] = language;
    if (requestOptions?.authenticated !== false && options.getAuthToken) {
      let bearer = token;
      if (bearer === undefined) {
        try {
          bearer = (await options.getAuthToken()) ?? undefined;
        } catch (providerError) {
          if (providerError instanceof SessionLostError) {
            options.onSessionEnded?.('sessionExpired');
            throw sessionLost();
          }
          // Could not get a token (no network to refresh it): not a reason to sign out.
          throw new ApiClientError({ kind: 'network' });
        }
      }
      if (bearer) {
        headers.Authorization = `Bearer ${bearer}`;
        onTokenSent(true);
      }
    }

    const sentAtMs = systemNowMs();
    const reportClock = (responseHeaders: unknown) => {
      const dateHeader = readDateHeader(responseHeaders);
      const offset = measureClockOffset({ dateHeader, sentAtMs, receivedAtMs: systemNowMs() });
      if (offset !== null) options.onClockOffset?.(offset);
    };

    try {
      const response = await instance.request<T>({
        ...config,
        headers,
        params: requestOptions?.params,
        signal: requestOptions?.signal,
      });
      reportClock(response.headers);
      return response.data;
    } catch (caught) {
      if (axios.isAxiosError(caught) && caught.response) reportClock(caught.response.headers);
      const error = toApiClientError(caught);
      if (error instanceof ApiClientError) options.onError?.(error);
      throw error;
    }
  }

  return {
    get: (url, o) => request({ method: 'GET', url }, o),
    post: (url, data, o) => request({ method: 'POST', url, data }, o),
    put: (url, data, o) => request({ method: 'PUT', url, data }, o),
    patch: (url, data, o) => request({ method: 'PATCH', url, data }, o),
    delete: (url, o) => request({ method: 'DELETE', url }, o),
  };
}

function readDateHeader(headers: unknown): string | undefined {
  if (typeof headers !== 'object' || headers === null) return undefined;
  const get = (headers as { get?: (n: string) => unknown }).get;
  const value =
    typeof get === 'function'
      ? get.call(headers, 'date')
      : (headers as Record<string, unknown>).date;
  return typeof value === 'string' ? value : undefined;
}
