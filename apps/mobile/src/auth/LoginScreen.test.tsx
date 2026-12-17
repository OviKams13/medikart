import { act } from 'react-test-renderer';
import { changeLanguage, initI18n } from '../i18n';
import { en } from '../i18n/en';
import { fr } from '../i18n/fr';
import { sessionEnded } from '../app/store';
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
    // French rules apply: five digits are too short
    await type(tree, '12345');
    await submit(tree);
    expect(error(tree)?.props.children).toBe(fr.login.errorTooShort);
    expect(navigate).not.toHaveBeenCalled();
  });

  test('a valid number of another country is understood but cannot get the code yet (5.14)', async () => {
    const tree = await show();
    await open(tree);
    await search(tree, 'france');
    await press(byTestId(tree, 'country-FR'));
    await type(tree, '06 12 34 56 78');
    await submit(tree);
    expect(navigate).not.toHaveBeenCalled();
    expect(error(tree)?.props.children).toBe(fr.login.errorDrcOnly);
    expect(textOf(tree)).toContain('+243');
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

  test('a number typed with +code is read in its own country: a DRC one passes from any picker country', async () => {
    const tree = await show();
    await open(tree);
    await search(tree, 'france');
    await press(byTestId(tree, 'country-FR'));
    await type(tree, '+243 812 345 678');
    await submit(tree);
    expect(navigate).toHaveBeenCalledWith('OtpVerification', { phone: '+243812345678' });
    expect(textOf(tree)).toContain('+243');
  });

  test('a +code number of another country is refused with the DRC-only message, in English too', async () => {
    const tree = await show();
    await act(() => changeLanguage('en'));
    await type(tree, '+33 6 12 34 56 78');
    await submit(tree);
    expect(navigate).not.toHaveBeenCalled();
    expect(error(tree)?.props.children).toBe(en.login.errorDrcOnly);
  });

  test('the message follows the typing: it goes away when the number becomes a DRC one', async () => {
    const tree = await show();
    await type(tree, '+33 6 12 34 56 78');
    await submit(tree);
    expect(error(tree)).toBeDefined();
    await type(tree, '812 345 678');
    expect(error(tree)).toBeUndefined();
  });

  describe('why the person is back on the login (5.13, 5.14)', () => {
    const NOTICE = 'login-notice';

    test('no explanation after a normal start', async () => {
      const tree = await show();
      expect(queryTestId(tree, NOTICE)).toBeUndefined();
    });

    test('a deleted account is told clearly', async () => {
      const tree = await show();
      await act(async () => {
        rendered!.services.store.dispatch(sessionEnded('accountDeleted'));
      });
      expect(byTestId(tree, NOTICE).props.children).toBe(fr.errors.ACCOUNT_DELETED);
      expect(byTestId(tree, NOTICE).props.accessibilityRole).toBe('alert');
    });

    test('a session that could not be renewed says that the session expired', async () => {
      const tree = await show();
      await act(async () => {
        rendered!.services.store.dispatch(sessionEnded('sessionExpired'));
      });
      expect(byTestId(tree, NOTICE).props.children).toBe(fr.errors.UNAUTHENTICATED);
    });

    test('the explanation goes away when the person starts a new attempt', async () => {
      const tree = await show();
      await act(async () => {
        rendered!.services.store.dispatch(sessionEnded('accountDeleted'));
      });
      await type(tree, '812 345 678');
      await submit(tree);
      expect(queryTestId(tree, NOTICE)).toBeUndefined();
      expect(rendered!.services.store.getState().session.notice).toBeNull();
    });
  });
});
