import type { CreateUserRequest, UpdateUserRequest, UserResponse } from '@medikart/shared';
import { ApiClientError, type ApiClient } from '../api';

/**
 * The account of the signed-in person on our server (`/users/me`, 5.6). Firebase says who the
 * person is; these calls say whether Medikart already knows them.
 */

/**
 * `GET /users/me`. `null` when there is no account yet: the server answers 403 `FORBIDDEN` to a
 * valid token without an account. A deleted account is a different answer, 403 `ACCOUNT_DELETED`
 * (5.14), thrown like any other error: it must never be mistaken for "no account yet".
 */
export async function fetchMyAccount(client: ApiClient): Promise<UserResponse | null> {
  try {
    return await client.get<UserResponse>('/users/me');
  } catch (error) {
    if (error instanceof ApiClientError && error.status === 403 && error.code === 'FORBIDDEN') {
      return null;
    }
    throw error;
  }
}

/** `POST /users/me`: creates the account (201), or returns the existing one unchanged (200). */
export function createMyAccount(client: ApiClient, body: CreateUserRequest) {
  return client.post<UserResponse>('/users/me', body);
}

/** `PATCH /users/me`: only the fields sent change. A name completes the profile. */
export function updateMyAccount(client: ApiClient, body: UpdateUserRequest) {
  return client.patch<UserResponse>('/users/me', body);
}
