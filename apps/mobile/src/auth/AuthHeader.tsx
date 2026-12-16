import { Pressable, StyleSheet, View } from 'react-native';
import { AppText } from '../components';
import { useTheme } from '../theme';

/** Back arrow and title of the authentication screens, which have no native header (D1.1-06). */
export function AuthHeader({
  title,
  backLabel,
  onBack,
}: {
  title: string;
  backLabel: string;
  onBack: () => void;
}) {
  const theme = useTheme();
  const target = { width: theme.sizes.minTouchTarget, height: theme.sizes.minTouchTarget };
  return (
    <View style={[styles.row, { gap: theme.spacing.sm }]}>
      <Pressable
        testID="auth-back"
        onPress={onBack}
        accessibilityRole="button"
        accessibilityLabel={backLabel}
        style={[styles.back, target]}
      >
        <AppText variant="title">←</AppText>
      </Pressable>
      <AppText variant="heading" accessibilityRole="header">
        {title}
      </AppText>
    </View>
  );
}

const styles = StyleSheet.create({
  row: { flexDirection: 'row', alignItems: 'center' },
  back: { alignItems: 'center', justifyContent: 'center' },
});
