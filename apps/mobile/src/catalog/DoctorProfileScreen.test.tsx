import type { DoctorProfileResponse } from '@medikart/shared';
import { act } from 'react-test-renderer';
import { errorBody, routedAdapter, type FakeReply } from '../api/testUtils';
import { byTestId, press, queryTestId, renderScreen, textOf } from '../auth/testUtils';
import type { RenderedScreen } from '../auth/testUtils';
import { changeLanguage, initI18n } from '../i18n';
import { en } from '../i18n/en';
import { fr } from '../i18n/fr';
import {
  ABOUT_PREVIEW_LENGTH,
  DoctorProfileScreen,
  type DoctorProfileScreenProps,
} from './DoctorProfileScreen';
import { profile, settle } from './testUtils';

initI18n();

const navigate = jest.fn();
const goBack = jest.fn();
let rendered: RenderedScreen | undefined;

beforeEach(() => {
  navigate.mockClear();
  goBack.mockClear();
  jest.spyOn(console, 'warn').mockImplementation(() => undefined);
});
afterEach(async () => {
  await rendered?.unmount();
  rendered = undefined;
  jest.restoreAllMocks();
  await act(() => changeLanguage('fr'));
});

async function show(reply: () => FakeReply = () => ({ data: profile('a') })) {
  const adapter = routedAdapter(reply);
  const navigation = { navigate, goBack } as unknown as DoctorProfileScreenProps['navigation'];
  const route = {
    key: 'DoctorProfile',
    name: 'DoctorProfile',
    params: { doctorId: 'a' },
  } as DoctorProfileScreenProps['route'];
  rendered = await renderScreen(<DoctorProfileScreen navigation={navigation} route={route} />, {
    adapter,
  });
  await settle(rendered);
  return { tree: rendered.tree, adapter };
}

const showDoctor = (over: Partial<DoctorProfileResponse>) =>
  show(() => ({ data: profile('a', over) }));
const stat = (id: string) =>
  byTestId(rendered!.tree, `profile-stat-${id}`).props.accessibilityLabel;

describe('DoctorProfileScreen (6.13, EF-12)', () => {
  test('asks for this doctor and shows name, specialty, clinic and fee', async () => {
    const { tree, adapter } = await show();
    expect(adapter.calls.map((call) => call.url)).toEqual(['/doctors/a']);
    const text = textOf(tree);
    expect(text).toContain(fr.catalog.doctorName.replace('{{name}}', 'Name a'));
    expect(text).toContain('Pédiatrie | Clinique Test');
    expect(text).toContain('20 USD');
  });

  test("the four indicators are the server's numbers", async () => {
    await showDoctor({ patientsCount: 12, yearsExperience: 7, ratingAvg: 4.8, reviewsCount: 3 });
    expect(stat('patients')).toBe('Patients : 12');
    expect(stat('experience')).toBe('Ans d’exp. : 7');
    expect(stat('rating')).toBe('Note : 4,8');
    expect(stat('reviews')).toBe('Avis : 3');
  });

  test('"New" without a rating, and a dash when experience is not given', async () => {
    const { tree } = await showDoctor({ ratingAvg: null, yearsExperience: null });
    expect(stat('rating')).toBe(`Note : ${fr.catalog.newDoctor}`);
    expect(stat('experience')).toBe(`Ans d’exp. : ${fr.doctorProfile.notProvided}`);
    expect(textOf(tree)).toContain('—');
  });

  test('a doctor without a clinic (null) shows the specialty alone', async () => {
    const { tree } = await showDoctor({ clinic: null });
    const text = textOf(tree);
    expect(text).toContain('Pédiatrie');
    expect(text).not.toContain('|');
    expect(text).not.toContain('null');
  });

  test('initials without a photo, the photo when there is one', async () => {
    const { tree } = await show();
    expect(byTestId(tree, 'doctor-header-initials')).toBeDefined();
    await rendered!.unmount();

    const withPhoto = await showDoctor({ photoUrl: 'https://example.test/a.jpg' });
    expect(byTestId(withPhoto.tree, 'doctor-header-photo').props.source).toEqual({
      uri: 'https://example.test/a.jpg',
    });
  });

  test('a long presentation is folded until "Read more"', async () => {
    const about = 'a'.repeat(ABOUT_PREVIEW_LENGTH + 1);
    const { tree } = await showDoctor({ about });
    expect(byTestId(tree, 'profile-about').props.numberOfLines).toBe(3);
    await press(byTestId(tree, 'profile-read-more'));
    expect(byTestId(tree, 'profile-about').props.numberOfLines).toBeUndefined();
    expect(textOf(tree)).toContain(fr.doctorProfile.showLess);
  });

  test('a short presentation is shown in full; without one there is no section', async () => {
    const { tree } = await showDoctor({ about: 'Court.' });
    expect(byTestId(tree, 'profile-about').props.numberOfLines).toBeUndefined();
    expect(queryTestId(tree, 'profile-read-more')).toBeUndefined();
    await rendered!.unmount();

    const without = await showDoctor({ about: null });
    expect(textOf(without.tree)).not.toContain(fr.doctorProfile.about);
  });

  test('"Book appointment" opens the booking route for this doctor; back arrow', async () => {
    const { tree } = await show();
    await press(byTestId(tree, 'profile-book'));
    expect(navigate).toHaveBeenCalledWith('BookingStep1', { doctorId: 'a' });
    await press(byTestId(tree, 'profile-back'));
    expect(goBack).toHaveBeenCalled();
  });

  test('a doctor no longer listed (404): translated error, no booking, retry', async () => {
    let gone = true;
    const { tree } = await show(() =>
      gone ? { status: 404, data: errorBody('NOT_FOUND') } : { data: profile('a') },
    );
    expect(textOf(tree)).toContain(fr.errors.NOT_FOUND);
    expect(queryTestId(tree, 'profile-book')).toBeUndefined();
    gone = false;
    await press(byTestId(tree, 'retry'));
    await settle(rendered!);
    expect(byTestId(tree, 'profile-book')).toBeDefined();
  });

  test('a loader while the profile is on its way, and no booking yet', async () => {
    const navigation = { navigate, goBack } as unknown as DoctorProfileScreenProps['navigation'];
    const route = {
      key: 'DoctorProfile',
      name: 'DoctorProfile',
      params: { doctorId: 'a' },
    } as DoctorProfileScreenProps['route'];
    // A server that never answers.
    rendered = await renderScreen(<DoctorProfileScreen navigation={navigation} route={route} />, {
      adapter: () => new Promise<never>(() => undefined),
    });
    expect(byTestId(rendered.tree, 'profile-loading')).toBeDefined();
    expect(queryTestId(rendered.tree, 'profile-book')).toBeUndefined();
  });

  test('follows the language', async () => {
    await act(() => changeLanguage('en'));
    const { tree } = await show();
    expect(textOf(tree)).toContain(en.doctorProfile.book);
    expect(textOf(tree)).toContain(en.doctorProfile.fee);
  });
});
