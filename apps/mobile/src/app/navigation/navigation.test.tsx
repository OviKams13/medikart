import { NavigationContainer } from '@react-navigation/native';
import { I18nextProvider } from 'react-i18next';
import { act, create, type ReactTestRenderer } from 'react-test-renderer';
import { changeLanguage, initI18n } from '../../i18n';
import { en } from '../../i18n/en';
import { fr } from '../../i18n/fr';
import { CONSENT_VERSION } from '../../auth';
import { fakeAdapter } from '../../api/testUtils';
import { AppProviders } from '../AppProviders';
import { createAppServices, type AppServices } from '../services';
import { memoryStorage } from '../store/testStorage';
import type { PersistedDeviceState } from '../store';
import { navigationRef, RootNavigator, type SessionStatus } from '.';

// What the device saved: a first launch, onboarding done, or onboarding and consent done (5.7, 5.8).
const FIRST_LAUNCH: PersistedDeviceState = { onboardingSeen: false, consent: null };
const ONBOARDED: PersistedDeviceState = { onboardingSeen: true, consent: null };
const CONSENTED: PersistedDeviceState = {
  onboardingSeen: true,
  consent: { version: CONSENT_VERSION, acceptedAt: '2026-12-15T10:00:00Z' },
};

// The services of the current test: the store holds the saved device state, the HTTP layer is fake.
let services: AppServices;

function tree(status: SessionStatus, showDevScreens = false) {
  return (
    <AppProviders services={services}>
      <I18nextProvider i18n={initI18n()}>
        <NavigationContainer ref={navigationRef}>
          <RootNavigator sessionStatus={status} showDevScreens={showDevScreens} />
        </NavigationContainer>
      </I18nextProvider>
    </AppProviders>
  );
}

let mounted: ReactTestRenderer | undefined;

async function render(status: SessionStatus, showDevScreens = false, device = CONSENTED) {
  services = createAppServices({
    adapter: fakeAdapter({ data: { minimumVersion: '0.0.1', legalLinks: {}, support: {} } }),
    storage: memoryStorage(device),
    queryRetryDelay: 0,
  });
  let renderer!: ReactTestRenderer;
  await act(async () => {
    renderer = create(tree(status, showDevScreens));
  });
  mounted = renderer;
  return renderer;
}

const text = (renderer: ReactTestRenderer) => JSON.stringify(renderer.toJSON());
const routeNames = () => navigationRef.getRootState()?.routes.map((route) => route.name);
const registeredNames = () => navigationRef.getRootState()?.routeNames;
const currentRoute = () => navigationRef.getCurrentRoute()?.name;

afterEach(async () => {
  await act(async () => mounted?.unmount());
  services?.queryClient.clear();
  mounted = undefined;
  await act(() => changeLanguage('fr'));
});

describe('session state decides the screen (report §7.1)', () => {
  test('restoring: the splash only', async () => {
    const renderer = await render('restoring');
    expect(routeNames()).toEqual(['Splash']);
    expect(text(renderer)).toContain(fr.screens.splash);
  });

  test('signed out on a first launch: the auth stack, starting at onboarding', async () => {
    const renderer = await render('signedOut', false, FIRST_LAUNCH);
    expect(routeNames()).toEqual(['Auth']);
    expect(currentRoute()).toBe('Onboarding');
    expect(text(renderer)).toContain(fr.onboarding.page1Title);
  });

  test('signed out, onboarding already seen: the consent comes next', async () => {
    const renderer = await render('signedOut', false, ONBOARDED);
    expect(currentRoute()).toBe('Consent');
    expect(text(renderer)).toContain(fr.consent.title);
  });

  test('signed out, onboarding seen and consent given: straight to login', async () => {
    const renderer = await render('signedOut');
    expect(currentRoute()).toBe('Login');
    expect(text(renderer)).toContain(fr.login.title);
  });

  test('a consent of an older version is asked again', async () => {
    const outdated = {
      onboardingSeen: true,
      consent: { version: CONSENT_VERSION - 1, acceptedAt: '2026-01-01T00:00:00Z' },
    };
    await render('signedOut', false, outdated);
    expect(currentRoute()).toBe('Consent');
  });

  test('signed in: the app stack, starting at the Home tab with the four tabs', async () => {
    const renderer = await render('signedIn');
    expect(routeNames()).toEqual(['App']);
    expect(currentRoute()).toBe('Home');
    const output = text(renderer);
    for (const label of ['home', 'appointments', 'settings', 'profile'] as const) {
      expect(output).toContain(fr.screens[label]);
    }
  });

  test('changing the state swaps Auth for App with no manual navigation', async () => {
    const renderer = await render('signedOut');
    await act(async () => {
      renderer.update(tree('signedIn'));
    });
    expect(routeNames()).toEqual(['App']);
    expect(text(renderer)).not.toContain(fr.login.title);
    await act(async () => {
      renderer.update(tree('signedOut'));
    });
    expect(routeNames()).toEqual(['Auth']);
  });

  test('titles follow the language', async () => {
    await act(() => changeLanguage('en'));
    const renderer = await render('signedOut', false, FIRST_LAUNCH);
    expect(text(renderer)).toContain(en.onboarding.page1Title);
  });
});

describe('screens of the tree', () => {
  test('once onboarding and consent are done: Login -> OTP -> Profile completion', async () => {
    const renderer = await render('signedOut');
    expect(registeredNames()).not.toContain('Onboarding');
    expect(registeredNames()).not.toContain('Consent');
    await act(async () => {
      navigationRef.navigate('Auth', {
        screen: 'OtpVerification',
        params: { phone: '+243812345678' },
      });
    });
    expect(currentRoute()).toBe('OtpVerification');
    expect(text(renderer)).toContain(fr.screens.otp);
    expect(text(renderer)).toContain('+243812345678');
    await act(async () => {
      navigationRef.navigate('Auth', { screen: 'ProfileCompletion' });
    });
    expect(currentRoute()).toBe('ProfileCompletion');
    expect(text(renderer)).toContain(fr.screens.profileCompletion);
  });

  test('screens above the tabs open with typed params and show their translated title', async () => {
    const renderer = await render('signedIn');
    const cases = [
      ['Doctors', { symptomCode: 'FEVER' }, 'doctors'],
      ['DoctorProfile', { doctorId: 'd1' }, 'doctorProfile'],
      ['BookingStep1', { doctorId: 'd1' }, 'booking1'],
      ['BookingStep2', { doctorId: 'd1' }, 'booking2'],
      ['AppointmentDetail', { appointmentId: 'a1' }, 'appointmentDetail'],
      ['Notifications', undefined, 'notifications'],
    ] as const;
    for (const [screen, params, key] of cases) {
      await act(async () => {
        navigationRef.navigate('App', { screen, params } as never);
      });
      expect(currentRoute()).toBe(screen);
      expect(text(renderer)).toContain(fr.screens[key]);
      await act(async () => {
        navigationRef.goBack();
      });
      expect(currentRoute()).toBe('Home');
    }
  });

  test('the search screen opens above the tabs and goes back', async () => {
    const renderer = await render('signedIn');
    await act(async () => {
      navigationRef.navigate('App', { screen: 'Search' });
    });
    expect(currentRoute()).toBe('Search');
    expect(text(renderer)).toContain(fr.catalog.typeToSearch);
    await act(async () => {
      navigationRef.goBack();
    });
    expect(currentRoute()).toBe('Home');
  });

  test('the voice call cannot be left by going back', async () => {
    await render('signedIn');
    await act(async () => {
      navigationRef.navigate('App', { screen: 'VoiceCall', params: { appointmentId: 'a1' } });
    });
    expect(currentRoute()).toBe('VoiceCall');
    await act(async () => {
      navigationRef.goBack();
    });
    expect(currentRoute()).toBe('VoiceCall');
  });
});

describe('development gallery', () => {
  test('registered in development builds only', async () => {
    await render('signedOut', true);
    expect(registeredNames()).toContain('DevGallery');
    await act(async () => {});
  });

  test('absent from the navigation tree otherwise', async () => {
    await render('signedOut', false);
    expect(registeredNames()).not.toContain('DevGallery');
  });
});

describe('typed routes', () => {
  test('wrong route names and params do not compile (checked by `yarn typecheck`)', () => {
    const neverCalled = () => {
      navigationRef.navigate('App', { screen: 'DoctorProfile', params: { doctorId: 'd1' } });
      // @ts-expect-error unknown route
      navigationRef.navigate('Nowhere');
      // @ts-expect-error the doctor identifier is required
      navigationRef.navigate('App', { screen: 'DoctorProfile', params: {} });
      // @ts-expect-error identifiers are strings
      navigationRef.navigate('App', { screen: 'AppointmentDetail', params: { appointmentId: 1 } });
    };
    expect(typeof neverCalled).toBe('function');
  });
});
