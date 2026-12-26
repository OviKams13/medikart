import { NavigationContainer } from '@react-navigation/native';
import type { ElementType } from 'react';
import { I18nextProvider } from 'react-i18next';
import { act, create, type ReactTestInstance, type ReactTestRenderer } from 'react-test-renderer';
import { routedAdapter } from '../../api/testUtils';
import { CONSENT_VERSION } from '../../auth';
import { press } from '../../auth/testUtils';
import { BookingStep1Screen } from '../../booking';
import { DoctorProfileScreen, DoctorsScreen, HomeScreen, SearchScreen } from '../../catalog';
import { account, doctor, page, pause, profile, SYMPTOMS } from '../../catalog/testUtils';
import { initI18n } from '../../i18n';
import { fr } from '../../i18n/fr';
import { AppProviders } from '../AppProviders';
import { createAppServices, type AppServices } from '../services';
import { memoryStorage } from '../store/testStorage';
import { navigationRef, RootNavigator } from '.';

/** 6.15: from the home screen to a doctor profile through the real navigator, without a device. */

let services: AppServices;
let tree: ReactTestRenderer;

/** Every doctor request made, as "path?symptom". */
let requests: string[];

async function start() {
  requests = [];
  const adapter = routedAdapter(({ url, params }) => {
    if (url.startsWith('/doctors')) {
      requests.push(params.symptom ? `${url}?${String(params.symptom)}` : url);
    }
    if (url === '/users/me') return account;
    if (url === '/symptoms') return { data: SYMPTOMS };
    if (url === '/doctors/search') return { data: page([doctor('s')]) };
    if (url === '/doctors') return { data: page([doctor(params.symptom ? 'f' : 'a')]) };
    if (url.startsWith('/doctors/')) return { data: profile(url.slice('/doctors/'.length)) };
    return { data: { minimumVersion: '0.0.1', legalLinks: {}, support: {} } };
  });
  services = createAppServices({
    adapter,
    storage: memoryStorage({
      onboardingSeen: true,
      consent: { version: CONSENT_VERSION, acceptedAt: '2026-12-15T10:00:00Z' },
    }),
    queryRetryDelay: 0,
  });
  await act(async () => {
    tree = create(
      <AppProviders services={services}>
        <I18nextProvider i18n={initI18n()}>
          <NavigationContainer ref={navigationRef}>
            <RootNavigator sessionStatus="signedIn" showDevScreens={false} />
          </NavigationContainer>
        </I18nextProvider>
      </AppProviders>,
    );
  });
  await settle();
}

afterEach(async () => {
  await act(async () => tree.unmount());
  services.queryClient.clear();
});

async function settle() {
  for (let i = 0; i < 100; i++) {
    await pause(5);
    if (services.queryClient.isFetching() === 0) break;
  }
  await pause(5);
}

/** Screens under the current one stay mounted: every lookup is made inside one screen. */
function on(screen: ElementType, testID: string): ReactTestInstance {
  const found = tree.root
    .findByType(screen)
    .findAll((node) => typeof node.type === 'string' && node.props.testID === testID);
  if (found.length === 0) throw new Error(`No element with testID "${testID}"`);
  return found[0];
}

async function tap(screen: ElementType, testID: string) {
  await press(on(screen, testID));
  await settle();
}

async function back() {
  await act(async () => navigationRef.goBack());
  await settle();
}

const current = () => navigationRef.getCurrentRoute();
const Home = HomeScreen;
const Doctors = DoctorsScreen;
const Search = SearchScreen;
const Profile = DoctorProfileScreen;

describe('finding a doctor (6.15)', () => {
  test('a Top Doctors card opens the profile of that doctor, and back returns home', async () => {
    await start();
    await tap(Home, 'doctor-card-a');
    expect(current()).toMatchObject({ name: 'DoctorProfile', params: { doctorId: 'a' } });
    expect(requests).toContain('/doctors/a');
    expect(on(Profile, 'profile-book')).toBeDefined();
    await tap(Profile, 'profile-back');
    expect(current()?.name).toBe('Home');
  });

  test('symptom chip, "See all", a card, the profile, booking, and back with the filter kept', async () => {
    await start();
    await tap(Home, 'chip-FEVER');
    expect(requests).toContain('/doctors?FEVER');

    await tap(Home, 'home-see-all');
    expect(current()).toMatchObject({ name: 'Doctors', params: { symptomCode: 'FEVER' } });
    expect(on(Doctors, 'chip-FEVER').props.accessibilityState.selected).toBe(true);

    await tap(Doctors, 'doctor-card-f');
    expect(current()).toMatchObject({ name: 'DoctorProfile', params: { doctorId: 'f' } });

    await tap(Profile, 'profile-book');
    expect(current()).toMatchObject({ name: 'BookingStep1', params: { doctorId: 'f' } });
    expect(tree.root.findByType(BookingStep1Screen)).toBeDefined();

    await back();
    await back();
    expect(current()?.name).toBe('Doctors');
    expect(on(Doctors, 'chip-FEVER').props.accessibilityState.selected).toBe(true);
  });

  test('search from home, open a result, and back to the same search', async () => {
    await start();
    await tap(Home, 'home-search');
    expect(current()?.name).toBe('Search');
    await act(async () => on(Search, 'search-input').props.onChangeText('name'));
    await pause(350); // past the 300 ms debounce
    await settle();

    await tap(Search, 'doctor-card-s');
    expect(current()).toMatchObject({ name: 'DoctorProfile', params: { doctorId: 's' } });
    expect(requests).toContain('/doctors/s');
    expect(JSON.stringify(tree.toJSON())).toContain(fr.doctorProfile.book);

    await back();
    expect(current()?.name).toBe('Search');
    expect(on(Search, 'search-input').props.value).toBe('name');
    expect(services.store.getState().search.recent).toEqual(['name']);
  });
});
