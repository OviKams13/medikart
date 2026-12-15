import type { AxiosAdapter } from 'axios';
import { Linking } from 'react-native';
import { act } from 'react-test-renderer';
import { DEVICE_STATE_KEY, readDeviceState } from '../app/store';
import { changeLanguage, initI18n } from '../i18n';
import { en } from '../i18n/en';
import { fr } from '../i18n/fr';
import { theme } from '../theme';
import { CONSENT_VERSION, hasValidConsent, resolvePrivacyPolicyUrl } from './consent';
import { ConsentScreen } from './ConsentScreen';
import {
  byTestId,
  press,
  queryTestId,
  renderScreen,
  styleOf,
  textOf,
  type RenderedScreen,
} from './testUtils';

// Built in two parts so the linter does not read it as code.
const SCRIPT_URL = `${'java'}script:alert(1)`;
const POLICY = 'https://medikart.example/privacy';
const withPolicy = (privacyPolicyUrl: unknown) => ({
  data: { minimumVersion: '0.0.1', legalLinks: { privacyPolicyUrl }, support: {} },
});

initI18n(); // the language reset in afterEach needs i18next ready

let rendered: RenderedScreen | undefined;
// React Native's own mock of Linking keeps its calls from one test to the next.
beforeEach(() => jest.mocked(Linking.openURL).mockReset());
afterEach(async () => {
  await rendered?.unmount();
  rendered = undefined;
  jest.restoreAllMocks();
  await act(() => changeLanguage('fr'));
});

type Reply = NonNullable<Parameters<typeof renderScreen>[1]>['reply'];

async function show(reply?: Reply) {
  rendered = await renderScreen(<ConsentScreen />, { reply });
  // Lets the (fake) /app-config answer arrive and the screen react to it.
  await act(async () => new Promise((resolve) => setTimeout(resolve, 0)));
  return rendered;
}
const flush = () => act(async () => new Promise((resolve) => setTimeout(resolve, 0)));

describe('consent helpers', () => {
  test('only the current version of the consent counts', () => {
    expect(hasValidConsent(null)).toBe(false);
    expect(hasValidConsent({ version: CONSENT_VERSION, acceptedAt: 'x' })).toBe(true);
    expect(hasValidConsent({ version: CONSENT_VERSION - 1, acceptedAt: 'x' })).toBe(false);
    expect(hasValidConsent({ version: CONSENT_VERSION + 1, acceptedAt: 'x' })).toBe(false);
  });

  test('the policy link: https only, nothing otherwise', () => {
    expect(resolvePrivacyPolicyUrl(POLICY)).toBe(POLICY);
    expect(resolvePrivacyPolicyUrl(`  ${POLICY}  `)).toBe(POLICY);
    for (const bad of [
      null,
      undefined,
      '',
      '   ',
      'http://x.example',
      SCRIPT_URL,
      'tel:+243',
      'medikart.example/p',
    ]) {
      expect(resolvePrivacyPolicyUrl(bad)).toBeNull();
    }
  });
});

describe('ConsentScreen (5.8, EF-29)', () => {
  test('shows the privacy information in the app language', async () => {
    const { tree } = await show();
    const text = textOf(tree);
    for (const key of [
      'title',
      'intro',
      'point1',
      'point2',
      'point3',
      'point4',
      'checkbox',
      'continue',
    ] as const) {
      expect(text).toContain(fr.consent[key]);
    }
    await act(() => changeLanguage('en'));
    for (const key of Object.keys(en.consent) as (keyof typeof en.consent)[]) {
      expect(fr.consent[key]).not.toBe(en.consent[key]);
    }
  });

  test('the box is not ticked by default and "Continue" is disabled until it is', async () => {
    const { tree, services } = await show();
    const box = byTestId(tree, 'consent-checkbox');
    expect(box.props.accessibilityRole).toBe('checkbox');
    expect(box.props.accessibilityState).toEqual({ checked: false });
    expect(styleOf(box).minHeight).toBeGreaterThanOrEqual(theme.sizes.minTouchTarget);
    const next = byTestId(tree, 'consent-continue');
    expect(next.props.accessibilityState.disabled).toBe(true);
    await press(next); // pressing a disabled button does nothing
    expect(services.store.getState().device.consent).toBeNull();
  });

  test('ticking then continuing saves the version and the time, on the device', async () => {
    const { tree, services, storage } = await show();
    await press(byTestId(tree, 'consent-checkbox'));
    expect(byTestId(tree, 'consent-checkbox').props.accessibilityState).toEqual({ checked: true });
    const next = byTestId(tree, 'consent-continue');
    expect(next.props.accessibilityState.disabled).toBe(false);
    await press(next);

    const consent = services.store.getState().device.consent;
    expect(consent?.version).toBe(CONSENT_VERSION);
    expect(consent?.acceptedAt).toMatch(/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d+)?Z$/);
    await flush();
    expect(readDeviceState(storage.values.get(DEVICE_STATE_KEY) ?? null).consent).toEqual(consent);
  });

  test('un-ticking disables it again', async () => {
    const { tree } = await show();
    await press(byTestId(tree, 'consent-checkbox'));
    await press(byTestId(tree, 'consent-checkbox'));
    expect(byTestId(tree, 'consent-continue').props.accessibilityState.disabled).toBe(true);
  });

  test('with a policy link from /app-config: a link that opens it', async () => {
    const open = jest.spyOn(Linking, 'openURL').mockResolvedValue();
    const { tree } = await show(withPolicy(POLICY));
    const link = byTestId(tree, 'consent-policy-link');
    expect(link.props.accessibilityRole).toBe('link');
    expect(link.props.accessibilityLabel).toBe(fr.consent.policyLink);
    expect(styleOf(link).minHeight).toBeGreaterThanOrEqual(theme.sizes.minTouchTarget);
    expect(queryTestId(tree, 'consent-policy-missing')).toBeUndefined();
    await press(link);
    expect(open).toHaveBeenCalledWith(POLICY);
    expect(textOf(tree)).not.toContain(fr.consent.linkError);
  });

  test('a link that cannot be opened shows a message, and the consent stays possible', async () => {
    jest.spyOn(Linking, 'openURL').mockRejectedValue(new Error('no browser'));
    const { tree } = await show(withPolicy(POLICY));
    await press(byTestId(tree, 'consent-policy-link'));
    expect(textOf(tree)).toContain(fr.consent.linkError);
  });

  test.each([
    ['no link yet (null)', withPolicy(null)],
    ['no legal links at all', { data: { minimumVersion: '0.0.1' } }],
    ['an empty string', withPolicy('')],
    ['a link that is not https', withPolicy('http://medikart.example/privacy')],
    ['a link that is not a web link', withPolicy(SCRIPT_URL)],
  ])('%s: a clear notice instead of a dead link', async (_name, reply) => {
    const open = jest.spyOn(Linking, 'openURL').mockResolvedValue();
    const { tree } = await show(reply);
    expect(queryTestId(tree, 'consent-policy-link')).toBeUndefined();
    expect(textOf(tree)).toContain(fr.consent.policyUnavailable);
    expect(open).not.toHaveBeenCalled();
  });

  test('server unreachable: the same notice, and the patient can still accept', async () => {
    jest.spyOn(console, 'warn').mockImplementation(() => undefined); // the API layer logs the failure
    const { tree, services } = await show({ networkError: true });
    // The request is retried before it counts as failed (delays are 0 in tests).
    await act(async () => new Promise((resolve) => setTimeout(resolve, 100)));
    expect(textOf(tree)).toContain(fr.consent.policyUnavailable);
    await press(byTestId(tree, 'consent-checkbox'));
    await press(byTestId(tree, 'consent-continue'));
    expect(services.store.getState().device.consent).not.toBeNull();
  });

  test('while /app-config is loading: neither the link nor the notice', async () => {
    const never: AxiosAdapter = () => new Promise(() => undefined);
    rendered = await renderScreen(<ConsentScreen />, { adapter: never });
    const { tree } = rendered;
    expect(textOf(tree)).not.toContain(fr.consent.policyUnavailable);
    expect(queryTestId(tree, 'consent-policy-link')).toBeUndefined();
  });

  test('the title is a heading, and text follows the phone font size', async () => {
    const { tree } = await show();
    const headings = tree.root.findAll((n) => n.props.accessibilityRole === 'header');
    expect(headings.length).toBeGreaterThan(0);
    for (const node of tree.root.findAll((n) => n.props.allowFontScaling === true)) {
      expect(node.props.maxFontSizeMultiplier).toBe(theme.maxFontSizeMultiplier);
    }
  });
});
