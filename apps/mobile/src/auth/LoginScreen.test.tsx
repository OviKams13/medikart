import { act } from 'react-test-renderer';
import { changeLanguage, initI18n } from '../i18n';
import { en } from '../i18n/en';
import { fr } from '../i18n/fr';
import { theme } from '../theme';
import { LoginScreen, type LoginScreenProps } from './LoginScreen';
import {
  byTestId,
  press,
  queryTestId,
  renderScreen,
  styleOf,
  textOf,
  type RenderedScreen,
} from './testUtils';

initI18n(); // the language reset in afterEach needs i18next ready

let rendered: RenderedScreen | undefined;
afterEach(async () => {
  await rendered?.unmount();
  rendered = undefined;
  await act(() => changeLanguage('fr'));
});

const navigate = jest.fn();
beforeEach(() => navigate.mockClear());

async function show(props: Partial<LoginScreenProps> = {}) {
  const navigation = { navigate } as unknown as LoginScreenProps['navigation'];
  const route = { key: 'Login', name: 'Login' } as LoginScreenProps['route'];
  rendered = await renderScreen(<LoginScreen navigation={navigation} route={route} {...props} />);
  return rendered.tree;
}

const type = (tree: RenderedScreen['tree'], text: string) =>
  act(async () => byTestId(tree, 'login-phone-input').props.onChangeText(text));
const submit = (tree: RenderedScreen['tree']) => press(byTestId(tree, 'login-phone-continue'));
const error = (tree: RenderedScreen['tree']) => queryTestId(tree, 'login-phone-error');
const dial = (tree: RenderedScreen['tree']) =>
  textOf(tree).includes('+243') ? '+243' : textOf(tree);

describe('LoginScreen (5.9, EF-03, D1.1-05)', () => {
  test('layout of the mockup: title, country code, number, phone button, Google button; no header', async () => {
    const tree = await show();
    const text = textOf(tree);
    expect(text).toContain(fr.login.title);
    expect(text).toContain(fr.login.phoneLabel);
    expect(text).toContain(fr.login.continueWithPhone);
    expect(text).toContain(fr.login.continueWithGoogle);
    expect(byTestId(tree, 'art-login')).toBeDefined();
    expect(byTestId(tree, 'login-google')).toBeDefined();
  });

  test('the DRC (+243) is selected by default', async () => {
    const tree = await show();
    expect(dial(tree)).toBe('+243');
    expect(byTestId(tree, 'login-country-button').props.accessibilityLabel).toBe(
      'Indicatif : République démocratique du Congo, +243. Changer de pays',
    );
  });

  test('texts in English', async () => {
    await act(() => changeLanguage('en'));
    const tree = await show();
    expect(textOf(tree)).toContain(en.login.title);
    expect(byTestId(tree, 'login-country-button').props.accessibilityLabel).toBe(
      'Country code: Democratic Republic of the Congo, +243. Change country',
    );
  });

  test('a valid DRC number, with or without the initial 0, goes to the next step in E.164', async () => {
    for (const typed of ['0812345678', '812345678', '081 234 5678']) {
      navigate.mockClear();
      const tree = await show();
      await type(tree, typed);
      await submit(tree);
      expect(navigate).toHaveBeenCalledTimes(1);
      expect(navigate).toHaveBeenCalledWith('OtpVerification', { phone: '+243812345678' });
      expect(error(tree)).toBeUndefined();
      await rendered?.unmount();
    }
  });

  test('nothing typed: an error under the field, no hand-off', async () => {
    const tree = await show();
    expect(error(tree)).toBeUndefined(); // no error before the patient has tried
    await submit(tree);
    expect(textOf(tree)).toContain(fr.login.errorEmpty);
    expect(byTestId(tree, 'login-phone-error').props.accessibilityRole).toBe('alert');
    expect(navigate).not.toHaveBeenCalled();
  });

  test.each([
    ['0812', 'errorTooShort'],
    ['08123456789012', 'errorTooLong'],
  ] as const)('%s: its own message', async (typed, key) => {
    const tree = await show();
    await type(tree, typed);
    await submit(tree);
    expect(textOf(tree)).toContain(fr.login[key]);
    expect(navigate).not.toHaveBeenCalled();
  });

  test('a well-sized number that does not exist names the country', async () => {
    const tree = await show();
    await type(tree, '0112345678');
    await submit(tree);
    expect(textOf(tree)).toContain(
      "Ce numéro n'est pas valide pour République démocratique du Congo.",
    );
  });

  test('after a first try the error follows the typing and disappears when the number is fine', async () => {
    const tree = await show();
    await type(tree, '0812');
    await submit(tree);
    expect(textOf(tree)).toContain(fr.login.errorTooShort);
    await type(tree, '08123456789012');
    expect(textOf(tree)).toContain(fr.login.errorTooLong);
    await type(tree, '0812345678');
    expect(error(tree)).toBeUndefined();
  });

  test('leaving the field with something wrong typed shows the error; leaving it empty does not', async () => {
    const tree = await show();
    await act(async () => byTestId(tree, 'login-phone-input').props.onBlur());
    expect(error(tree)).toBeUndefined();
    await type(tree, '0812');
    await act(async () => byTestId(tree, 'login-phone-input').props.onBlur());
    expect(textOf(tree)).toContain(fr.login.errorTooShort);
  });

  test('letters are not accepted in the field', async () => {
    const tree = await show();
    await type(tree, '08a1b2');
    expect(byTestId(tree, 'login-phone-input').props.value).toBe('0812');
  });

  test('the number field is a phone keypad with its label, the error as hint', async () => {
    const tree = await show();
    const input = byTestId(tree, 'login-phone-input');
    expect(input.props.keyboardType).toBe('phone-pad');
    expect(input.props.accessibilityLabel).toBe(fr.login.phoneLabel);
    expect(input.props.allowFontScaling).toBe(true);
    expect(input.props.maxFontSizeMultiplier).toBe(theme.maxFontSizeMultiplier);
    await submit(tree);
    expect(byTestId(tree, 'login-phone-input').props.accessibilityHint).toBe(fr.login.errorEmpty);
  });

  test('touch targets of at least 44 pt: country button and both main buttons', async () => {
    const tree = await show();
    const minHeight = (id: string) => styleOf(byTestId(tree, id)).minHeight as number;
    for (const id of ['login-country-button', 'login-phone-continue', 'login-google']) {
      expect(minHeight(id)).toBeGreaterThanOrEqual(theme.sizes.minTouchTarget);
    }
  });

  test('Google is only an entry point for now: it calls the handler 5.11 will provide', async () => {
    const onGooglePress = jest.fn();
    const tree = await show({ onGooglePress });
    await press(byTestId(tree, 'login-google'));
    expect(onGooglePress).toHaveBeenCalledTimes(1);
    expect(navigate).not.toHaveBeenCalled();
  });

  test('Google button without handler does nothing and does not crash', async () => {
    const tree = await show();
    await press(byTestId(tree, 'login-google'));
    expect(navigate).not.toHaveBeenCalled();
  });
});

describe('country picker', () => {
  const open = (tree: RenderedScreen['tree']) => press(byTestId(tree, 'login-country-button'));
  // The list only renders the first rows: search for a country to bring its row up.
  const search = (tree: RenderedScreen['tree'], text: string) =>
    act(async () => byTestId(tree, 'country-picker-search').props.onChangeText(text));

  test('closed until the country button is pressed; the DRC is first and marked', async () => {
    const tree = await show();
    expect(queryTestId(tree, 'country-picker-list')).toBeUndefined();
    await open(tree);
    const list = byTestId(tree, 'country-picker-list');
    expect(list.props.data[0].code).toBe('CD');
    expect(list.props.data.length).toBeGreaterThan(200);
    expect(byTestId(tree, 'country-CD').props.accessibilityState).toEqual({ selected: true });
  });

  test('choosing a country changes the dial code and the rules, and closes the picker', async () => {
    const tree = await show();
    await open(tree);
    await search(tree, 'france');
    await press(byTestId(tree, 'country-FR'));
    expect(queryTestId(tree, 'country-picker-list')).toBeUndefined();
    expect(textOf(tree)).toContain('+33');
    await type(tree, '06 12 34 56 78');
    await submit(tree);
    expect(navigate).toHaveBeenCalledWith('OtpVerification', { phone: '+33612345678' });
  });

  test('a DRC number is refused for another country (Belgium), with the country in the message', async () => {
    const tree = await show();
    await open(tree);
    await search(tree, 'belg');
    await press(byTestId(tree, 'country-BE'));
    await type(tree, '0812345678');
    await submit(tree);
    expect(navigate).not.toHaveBeenCalled();
    expect(textOf(tree)).toContain('Belgique');
  });

  test('search by name or by code narrows the list; nothing found says so', async () => {
    const tree = await show();
    await open(tree);
    await search(tree, 'congo');
    const codes = () =>
      byTestId(tree, 'country-picker-list').props.data.map((c: { code: string }) => c.code);
    expect(codes()).toEqual(expect.arrayContaining(['CD', 'CG']));
    await search(tree, '+242');
    expect(codes()).toEqual(['CG']);
    await search(tree, 'zzzz');
    expect(codes()).toEqual([]);
    expect(textOf(tree)).toContain(fr.countryPicker.empty);
  });

  test('rows are labelled buttons (name and code) of at least 44 pt; the close button too', async () => {
    const tree = await show();
    await open(tree);
    const row = byTestId(tree, 'country-CD');
    expect(row.props.accessibilityRole).toBe('button');
    expect(row.props.accessibilityLabel).toBe('République démocratique du Congo +243');
    const close = byTestId(tree, 'country-picker-close');
    expect(close.props.accessibilityLabel).toBe(fr.countryPicker.close);
    expect(styleOf(close).minHeight).toBeGreaterThanOrEqual(theme.sizes.minTouchTarget);
    expect(styleOf(row).minHeight).toBeGreaterThanOrEqual(theme.sizes.minTouchTarget);
  });

  test('closing (button or Android Back) keeps the current country', async () => {
    const tree = await show();
    await open(tree);
    await press(byTestId(tree, 'country-picker-close'));
    expect(queryTestId(tree, 'country-picker-list')).toBeUndefined();
    expect(textOf(tree)).toContain('+243');
    await open(tree);
    const modal = tree.root.findAll((n) => typeof n.props.onRequestClose === 'function')[0];
    await act(async () => modal.props.onRequestClose());
    expect(queryTestId(tree, 'country-picker-list')).toBeUndefined();
  });

  test('a number typed with +code moves the picker to its country at hand-off', async () => {
    const tree = await show();
    await type(tree, '+33 6 12 34 56 78');
    await submit(tree);
    expect(navigate).toHaveBeenCalledWith('OtpVerification', { phone: '+33612345678' });
    expect(textOf(tree)).toContain('+33');
  });
});
