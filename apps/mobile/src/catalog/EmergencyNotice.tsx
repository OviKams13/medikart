import { View } from 'react-native';
import { AppText } from '../components';
import { useTranslation } from '../i18n';
import { useTheme } from '../theme';

/**
 * The medical emergency notice (6.14, EF-29), on the home screen and the doctor profile. It gives no
 * phone number: the report names none.
 */
export function EmergencyNotice() {
  const theme = useTheme();
  const { t } = useTranslation();
  return (
    <View
      testID="emergency-notice"
      accessible
      style={{
        backgroundColor: theme.colors.surfaceMuted,
        borderRadius: theme.radius.md,
        padding: theme.spacing.md,
      }}
    >
      <AppText variant="caption" color="textSecondary" align="center">
        {t('emergency.notice')}
      </AppText>
    </View>
  );
}
