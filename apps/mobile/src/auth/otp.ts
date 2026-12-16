import { errorCodeOf } from './firebase';

/** Six digits, sent by Firebase (EF-04). */
export const OTP_LENGTH = 6;
/** Wait before another SMS can be asked for (EF-04). */
export const RESEND_DELAY_SECONDS = 30;
/** How long Android tries to read the SMS itself after a resend. */
export const AUTO_RETRIEVAL_SECONDS = 60;

export type OtpErrorKey =
  'errorWrongCode' | 'errorExpired' | 'errorTooMany' | 'errorNetwork' | 'errorGeneric';

/**
 * The message of a failure of the code screen: the four cases EF-04 asks to tell apart, and a
 * general one. The other login errors are 5.14.
 */
export function otpErrorKey(error: unknown): OtpErrorKey {
  switch (errorCodeOf(error)) {
    case 'auth/invalid-verification-code':
      return 'errorWrongCode';
    case 'auth/session-expired':
    case 'auth/code-expired':
      return 'errorExpired';
    case 'auth/too-many-requests':
    case 'auth/quota-exceeded':
      return 'errorTooMany';
    case 'auth/network-request-failed':
      return 'errorNetwork';
    default:
      return 'errorGeneric';
  }
}
