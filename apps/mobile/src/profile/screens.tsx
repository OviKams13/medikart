import { View } from 'react-native';
import { useLogout } from '../auth';
import { Button, PlaceholderScreen } from '../components';
import { useTranslation } from '../i18n';
import { useState } from 'react';

// Placeholders of the navigation tree (4.21): a translated title only, replaced by the real screens.

/** Settings: for now only the logout (5.13); language and account deletion come with their points. */
export function SettingsScreen() {
  const { t } = useTranslation();
  const logout = useLogout();
  const [leaving, setLeaving] = useState(false);
  return (
    <PlaceholderScreen title={t('screens.settings')}>
      <View>
        <Button
          testID="settings-logout"
          variant="outline"
          title={t('settings.logout')}
          loading={leaving}
          loadingAccessibilityLabel={t('settings.loggingOut')}
          onPress={() => {
            setLeaving(true);
            logout();
          }}
        />
      </View>
    </PlaceholderScreen>
  );
}

export function ProfileScreen() {
  const { t } = useTranslation();
  return <PlaceholderScreen title={t('screens.profile')} />;
}
