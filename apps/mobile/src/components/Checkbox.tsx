import { Pressable, StyleSheet, View } from 'react-native';
import { useTheme } from '../theme';
import { AppText } from './AppText';

export type CheckboxProps = {
  /** Already translated text next to the box. It is also the screen reader label. */
  label: string;
  checked: boolean;
  onChange: (checked: boolean) => void;
  testID?: string;
};

/** Box and label in one touch target (44 pt at least). Never ticked by default: the caller decides. */
export function Checkbox({ label, checked, onChange, testID }: CheckboxProps) {
  const theme = useTheme();
  return (
    <Pressable
      testID={testID}
      onPress={() => onChange(!checked)}
      accessibilityRole="checkbox"
      accessibilityLabel={label}
      accessibilityState={{ checked }}
      style={[styles.row, { minHeight: theme.sizes.minTouchTarget, gap: theme.spacing.md }]}
    >
      <View
        style={[
          styles.box,
          {
            width: theme.sizes.checkbox,
            height: theme.sizes.checkbox,
            borderRadius: theme.radius.sm / 2,
            borderWidth: theme.sizes.borderWidth,
            borderColor: checked ? theme.colors.primary : theme.colors.borderStrong,
            backgroundColor: checked ? theme.colors.primary : theme.colors.surface,
          },
        ]}
      >
        {checked ? (
          <AppText variant="label" color="onPrimary" importantForAccessibility="no">
            ✓
          </AppText>
        ) : null}
      </View>
      <AppText style={styles.label} importantForAccessibility="no">
        {label}
      </AppText>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  row: { flexDirection: 'row', alignItems: 'center' },
  box: { alignItems: 'center', justifyContent: 'center' },
  label: { flex: 1 },
});
