import type { ConsentRecord } from '../app/store';

/**
 * Version of the consent text. Raise it when the wording of the consent or of the privacy policy
 * changes in a way patients must accept again: everyone who accepted an older version is asked
 * once more, at the next launch (the auth navigator checks `hasValidConsent`).
 */
export const CONSENT_VERSION = 1;

/** The patient accepted the current version of the consent (5.8). */
export function hasValidConsent(consent: ConsentRecord | null): boolean {
  return consent !== null && consent.version === CONSENT_VERSION;
}

/**
 * The privacy policy link from `/app-config` (`legalLinks.privacyPolicyUrl`), or `null` while
 * there is none: the server sends nothing until the domain exists (15.8). Only `https` links are
 * opened, whatever the server says.
 */
export function resolvePrivacyPolicyUrl(url: string | null | undefined): string | null {
  const trimmed = url?.trim() ?? '';
  return trimmed.startsWith('https://') ? trimmed : null;
}
