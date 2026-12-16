/** Limits of `users.displayName` (ERD E1), the same as the server's. */
export const NAME_MIN_LENGTH = 2;
export const NAME_MAX_LENGTH = 60;

export function isValidName(name: string): boolean {
  const length = name.trim().length;
  return length >= NAME_MIN_LENGTH && length <= NAME_MAX_LENGTH;
}

/** The name of the Google account, cut to the limit. Nothing for a phone sign-in. */
export function suggestedName(accountName: string | null | undefined): string {
  const name = (accountName ?? '').trim().slice(0, NAME_MAX_LENGTH).trim();
  return isValidName(name) ? name : '';
}
