import { readFileSync } from 'fs';
import { join } from 'path';
import { getApp } from '@react-native-firebase/app';
import { GoogleAuthProvider, getAuth, signOut } from '@react-native-firebase/auth';
import { GoogleSignin } from '@react-native-google-signin/google-signin';
import { getFirebaseProjectId } from './firebase';

const mobileRoot = join(__dirname, '..', '..');
const readText = (...parts: string[]) => readFileSync(join(...parts), 'utf8');

describe('Firebase project of the build (5.2)', () => {
  it('comes from the native Firebase app', () => {
    expect(getFirebaseProjectId()).toBe('medikart-test');
  });

  it('is null when the native Firebase app is missing', () => {
    jest.mocked(getApp).mockImplementationOnce(() => {
      throw new Error('No Firebase App');
    });
    expect(getFirebaseProjectId()).toBeNull();
  });
});

describe('native modules are mocked in jest (5.1)', () => {
  it('provides the Firebase Auth functions used by the login', async () => {
    expect(getAuth().currentUser).toBeNull();
    await expect(signOut(getAuth())).resolves.toBeUndefined();
    expect(GoogleAuthProvider.credential('id-token')).toMatchObject({ idToken: 'id-token' });
  });

  it('provides Google Sign-In through the mock shipped by the library', async () => {
    GoogleSignin.configure({ webClientId: 'web-client-id' });
    await expect(GoogleSignin.hasPlayServices()).resolves.toBe(true);
  });
});

describe('Android Firebase setup (5.2)', () => {
  const rootGradle = readText(mobileRoot, 'android', 'build.gradle');
  const appGradle = readText(mobileRoot, 'android', 'app', 'build.gradle');

  it('applies the google-services plugin', () => {
    expect(rootGradle).toContain('classpath("com.google.gms:google-services:4.5.0")');
    expect(appGradle).toContain('apply plugin: "com.google.gms.google-services"');
  });

  it('has one flavor per Firebase project, with the same application id', () => {
    expect(appGradle).toMatch(/flavorDimensions "environment"/);
    for (const flavor of ['dev', 'staging', 'prod']) {
      expect(appGradle).toMatch(new RegExp(`\\n\\s+${flavor} \\{\\n\\s+dimension "environment"`));
    }
    expect(appGradle).not.toMatch(/applicationIdSuffix/);
    expect(appGradle).toContain('applicationId "com.medikart.patient"');
  });

  it('never builds the prod flavor in debug', () => {
    expect(appGradle).toContain(
      'variantBuilder.flavorName == "prod" && variantBuilder.buildType != "release"',
    );
    expect(appGradle).toContain(
      'debuggableVariants = ["devDebug", "devDebugOptimized", "stagingDebug", "stagingDebugOptimized"]',
    );
  });

  it('keeps every google-services.json out of Git', () => {
    const gitignore = readText(mobileRoot, '..', '..', '.gitignore');
    expect(gitignore.split(/\r?\n/)).toContain('google-services*.json');
  });
});
