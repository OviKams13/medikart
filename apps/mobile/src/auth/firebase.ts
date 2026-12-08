import { getApp } from '@react-native-firebase/app';

/**
 * Firebase project of this build (5.2). The native side reads it from the google-services.json
 * of the Android flavor (dev, staging or prod): JavaScript never holds Firebase settings itself.
 *
 * Returns `null` when the native Firebase app is not available (it should always be in a build
 * that compiled, because the Gradle plugin fails without the file).
 */
export function getFirebaseProjectId(): string | null {
  try {
    return getApp().options.projectId;
  } catch {
    return null;
  }
}
