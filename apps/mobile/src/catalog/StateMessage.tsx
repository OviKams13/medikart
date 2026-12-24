import { View } from 'react-native';
import { AppText, Button } from '../components';
import { useTranslation } from '../i18n';
import { useTheme } from '../theme';

export type StateMessageProps = {
  message: string;
  /** Present for an error: a button to try again. */
  onRetry?: () => void;
  testID?: string;
};

/** The empty and error states of the catalog screens (report §6, usability). */
export function StateMessage({ message, onRetry, testID }: StateMessageProps) {
  const theme = useTheme();
  const { t } = useTranslation();
  return (
    <View testID={testID} style={{ padding: theme.spacing.xl, gap: theme.spacing.md }}>
      <AppText
        color={onRetry ? 'danger' : 'textSecondary'}
        align="center"
        accessibilityRole={onRetry ? 'alert' : undefined}
      >
        {message}
      </AppText>
      {onRetry ? (
        <Button testID="retry" variant="outline" title={t('common.retry')} onPress={onRetry} />
      ) : null}
    </View>
  );
}
