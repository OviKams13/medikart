import { Dimensions } from 'react-native';
import { act } from 'react-test-renderer';
import { DEVICE_STATE_KEY, readDeviceState } from '../app/store';
import { changeLanguage, initI18n } from '../i18n';
import { en } from '../i18n/en';
import { fr } from '../i18n/fr';
import { theme } from '../theme';
import { OnboardingScreen } from './OnboardingScreen';
import { byTestId, press, renderScreen, styleOf, textOf, type RenderedScreen } from './testUtils';

initI18n(); // the language reset in afterEach needs i18next ready

let rendered: RenderedScreen | undefined;
afterEach(async () => {
  await rendered?.unmount();
  rendered = undefined;
  await act(() => changeLanguage('fr'));
});

async function show() {
  rendered = await renderScreen(<OnboardingScreen />);
  return rendered;
}

const label = (tree: RenderedScreen['tree']) =>
  byTestId(tree, 'onboarding-indicator').props.accessibilityLabel;
const flush = () => act(async () => new Promise((resolve) => setTimeout(resolve, 0)));

describe('OnboardingScreen (5.7, EF-02, D1.1-01)', () => {
  test('two pages: book a doctor, then consult by voice call, with a Get Started button', async () => {
    const { tree } = await show();
    const text = textOf(tree);
    expect(text).toContain(fr.onboarding.page1Title);
    expect(text).toContain(fr.onboarding.page2Title);
    expect(text).toContain(fr.onboarding.getStarted);
    expect(byTestId(tree, 'onboarding-pager').props.pagingEnabled).toBe(true);
    expect(byTestId(tree, 'art-book')).toBeDefined();
    expect(byTestId(tree, 'art-call')).toBeDefined();
  });

  test('no mention of chat, in either language (D1.1-02)', async () => {
    for (const language of ['fr', 'en'] as const) {
      await act(() => changeLanguage(language));
      const { tree, unmount } = await renderScreen(<OnboardingScreen />);
      expect(textOf(tree).toLowerCase()).not.toMatch(/chat|discussion|messag|tchat/);
      await unmount();
    }
  });

  test('every text exists in French and in English, and differs', async () => {
    await act(() => changeLanguage('en'));
    const { tree } = await show();
    const text = textOf(tree);
    for (const key of [
      'page1Title',
      'page1Body',
      'page2Title',
      'page2Body',
      'getStarted',
    ] as const) {
      expect(text).toContain(en.onboarding[key]);
      expect(fr.onboarding[key]).not.toBe(en.onboarding[key]);
    }
  });

  test('page indicator: a labelled adjustable element that follows swiping', async () => {
    const { tree } = await show();
    const indicator = byTestId(tree, 'onboarding-indicator');
    expect(indicator.props.accessibilityRole).toBe('adjustable');
    expect(indicator.props.accessibilityValue).toEqual({ min: 1, max: 2, now: 1 });
    expect(label(tree)).toBe('Page 1 sur 2');

    await act(async () => {
      byTestId(tree, 'onboarding-pager').props.onMomentumScrollEnd({
        nativeEvent: { contentOffset: { x: Dimensions.get('window').width } },
      });
    });
    expect(label(tree)).toBe('Page 2 sur 2');
    expect(byTestId(tree, 'onboarding-indicator').props.accessibilityValue.now).toBe(2);
  });

  test('a screen reader changes page with increment / decrement, within the two pages', async () => {
    const { tree } = await show();
    const action = (actionName: string) =>
      act(async () => {
        byTestId(tree, 'onboarding-indicator').props.onAccessibilityAction({
          nativeEvent: { actionName },
        });
      });
    await action('decrement'); // already on the first page
    expect(label(tree)).toBe('Page 1 sur 2');
    await action('increment');
    expect(label(tree)).toBe('Page 2 sur 2');
    await action('increment');
    expect(label(tree)).toBe('Page 2 sur 2');
    await action('decrement');
    expect(label(tree)).toBe('Page 1 sur 2');
  });

  test('only the visible page is exposed to the screen reader', async () => {
    const { tree } = await show();
    const hiddenFlags = () =>
      tree.root
        .findAll(
          (n) => typeof n.type === 'string' && n.props.accessibilityElementsHidden !== undefined,
        )
        .filter((n) => n.props.testID === undefined)
        .map((n) => n.props.accessibilityElementsHidden);
    expect(hiddenFlags()).toEqual([false, true]);
    await act(async () => {
      byTestId(tree, 'onboarding-pager').props.onMomentumScrollEnd({
        nativeEvent: { contentOffset: { x: Dimensions.get('window').width } },
      });
    });
    expect(hiddenFlags()).toEqual([true, false]);
  });

  test('illustrations are decorative: hidden from screen readers', async () => {
    const { tree } = await show();
    const art = byTestId(tree, 'art-book');
    expect(art.props.importantForAccessibility).toBe('no-hide-descendants');
    expect(art.props.accessibilityElementsHidden).toBe(true);
  });

  test('"Get Started" is a labelled button of at least 44 pt', async () => {
    const { tree } = await show();
    const button = byTestId(tree, 'onboarding-start');
    expect(button.props.accessibilityRole).toBe('button');
    expect(button.props.accessibilityLabel).toBe(fr.onboarding.getStarted);
    expect(styleOf(button).minHeight).toBeGreaterThanOrEqual(theme.sizes.minTouchTarget);
  });

  test('pressing it saves "seen" on the device: the flag survives a restart', async () => {
    const { tree, services, storage } = await show();
    expect(services.store.getState().device.onboardingSeen).toBe(false);
    expect(storage.values.has(DEVICE_STATE_KEY)).toBe(false);
    await press(byTestId(tree, 'onboarding-start'));
    expect(services.store.getState().device.onboardingSeen).toBe(true);
    await flush();
    expect(readDeviceState(storage.values.get(DEVICE_STATE_KEY) ?? null).onboardingSeen).toBe(true);
  });

  test('text follows the phone font size', async () => {
    const { tree } = await show();
    const texts = tree.root.findAll((n) => n.props.allowFontScaling === true);
    expect(texts.length).toBeGreaterThan(2);
    for (const node of texts) {
      expect(node.props.maxFontSizeMultiplier).toBe(theme.maxFontSizeMultiplier);
    }
  });
});
