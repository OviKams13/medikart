import { createContext, useContext } from 'react';

/**
 * The Google web client id of this build (5.11): a public identifier of the Firebase project, not
 * a secret. It comes from the Android flavor (`android/app/src/<flavor>/res/values/
 * google_auth.xml`), handed to the root component by `MainActivity`.
 */
export const GoogleWebClientIdContext = createContext<string | null>(null);

export const useGoogleWebClientId = () => useContext(GoogleWebClientIdContext);
