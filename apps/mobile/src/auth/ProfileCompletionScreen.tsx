import { getAuth } from '@react-native-firebase/auth';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { useState } from 'react';
import { View } from 'react-native';
import { getTimeZone } from 'react-native-localize';
import { ApiClientError, useApiClient, useApiErrorMessage } from '../api';
import type { AuthStackParamList } from '../app/navigation/types';
import { sessionStatusChanged, useAppDispatch, useAppSelector } from '../app/store';
import { AppText, Button, ScreenContainer, TextField } from '../components';
import { useLocale, useTranslation } from '../i18n';
import { useTheme } from '../theme';
import { createMyAccount, updateMyAccount } from './account';
import { isValidName, NAME_MAX_LENGTH, suggestedName } from './profileName';

/**
 * Profile completion (report EF-06), mandatory on the first login: there is no way into the app
 * without a name. The name of a Google account is proposed. The optional photo of the report waits
 * for the photo upload endpoint (image storage).
 *
 * Saving creates the account (with the consent given on this phone, 5.8) and then writes the name.
 * Both steps can be repeated: the creation returns the existing account. A phone number or an
 * email that another account already uses (`PHONE_EXISTS`, `EMAIL_EXISTS`, 5.14) is shown with its
 * own message (translated from the code).
 */
export function ProfileCompletionScreen({
  navigation,
}: {
  navigation?: Pick<NativeStackNavigationProp<AuthStackParamList>, 'reset'>;
}) {
  const theme = useTheme();
  const { t } = useTranslation();
  const locale = useLocale();
  const client = useApiClient();
  const dispatch = useAppDispatch();
  const apiErrorMessage = useApiErrorMessage();
  const consent = useAppSelector((state) => state.device.consent);
  const [name, setName] = useState(() => suggestedName(getAuth().currentUser?.displayName));
  const [showNameError, setShowNameError] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const save = async () => {
    setShowNameError(true);
    // This screen only exists once the consent is given (AuthNavigator).
    if (!isValidName(name) || !consent) return;
    setError(null);
    setSaving(true);
    try {
      await createMyAccount(client, {
        consentVersion: String(consent.version),
        locale,
        timezone: getTimeZone(),
      });
      await updateMyAccount(client, { displayName: name.trim() });
      dispatch(sessionStatusChanged('signedIn'));
    } catch (caught) {
      // Deleted in the meantime: the client has signed the person out; the login explains it.
      if (caught instanceof ApiClientError && caught.code === 'ACCOUNT_DELETED' && navigation) {
        navigation.reset({ index: 0, routes: [{ name: 'Login' }] });
        return;
      }
      setError(apiErrorMessage(caught));
      setSaving(false);
    }
  };

  return (
    <ScreenContainer scroll>
      <View style={{ gap: theme.spacing.lg }}>
        <AppText variant="title" accessibilityRole="header">
          {t('screens.profileCompletion')}
        </AppText>
        <AppText color="textSecondary">{t('profileCompletion.intro')}</AppText>
        <TextField
          testID="profile-name"
          label={t('profileCompletion.nameLabel')}
          placeholder={t('profileCompletion.namePlaceholder')}
          value={name}
          onChangeText={setName}
          error={showNameError && !isValidName(name) ? t('profileCompletion.nameError') : undefined}
          maxLength={NAME_MAX_LENGTH}
          autoCapitalize="words"
          autoComplete="name"
          textContentType="name"
          returnKeyType="done"
          onSubmitEditing={save}
          editable={!saving}
        />
        {error ? (
          <AppText testID="profile-error" color="danger" accessibilityRole="alert">
            {error}
          </AppText>
        ) : null}
        <Button
          testID="profile-save"
          title={t('profileCompletion.save')}
          loading={saving}
          loadingAccessibilityLabel={t('common.loading')}
          onPress={save}
        />
      </View>
    </ScreenContainer>
  );
}
