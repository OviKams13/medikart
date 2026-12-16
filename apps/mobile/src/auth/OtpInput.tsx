import type { ComponentRef, Ref } from 'react';
import { StyleSheet, TextInput, View } from 'react-native';
import { AppText } from '../components';
import { useTheme } from '../theme';
import { OTP_LENGTH } from './otp';

/** The native field, to give it the focus back. */
export type OtpFieldRef = ComponentRef<typeof TextInput>;

export type OtpInputProps = {
  ref?: Ref<OtpFieldRef>;
  value: string;
  onChange: (code: string) => void;
  accessibilityLabel: string;
  invalid?: boolean;
};

/**
 * Six boxes (EF-04) drawn over one invisible text field. One field, not six, so that pasting the
 * whole code, the keyboard's SMS suggestion, deleting and screen readers all work as usual.
 */
export function OtpInput({
  ref,
  value,
  onChange,
  accessibilityLabel,
  invalid = false,
}: OtpInputProps) {
  const theme = useTheme();
  return (
    <View>
      <View
        style={[styles.row, { gap: theme.spacing.sm }]}
        importantForAccessibility="no-hide-descendants"
        accessibilityElementsHidden
      >
        {Array.from({ length: OTP_LENGTH }, (_, index) => {
          const current = index === Math.min(value.length, OTP_LENGTH - 1);
          return (
            <View
              key={index}
              testID={`otp-box-${index}`}
              style={[
                styles.box,
                {
                  minHeight: theme.sizes.inputHeight,
                  borderRadius: theme.radius.md,
                  borderWidth: theme.sizes.borderWidth,
                  borderColor: invalid
                    ? theme.colors.danger
                    : current
                      ? theme.colors.primary
                      : theme.colors.borderStrong,
                },
              ]}
            >
              <AppText variant="title">{value[index] ?? ''}</AppText>
            </View>
          );
        })}
      </View>
      <TextInput
        ref={ref}
        testID="otp-input"
        value={value}
        // Keeps digits only: a pasted "123 456" or "Code: 123456" gives 123456.
        onChangeText={(text) => onChange(text.replace(/\D/g, '').slice(0, OTP_LENGTH))}
        accessibilityLabel={accessibilityLabel}
        keyboardType="number-pad"
        autoComplete="sms-otp"
        textContentType="oneTimeCode"
        importantForAutofill="yes"
        autoFocus
        caretHidden
        style={styles.input}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  row: { flexDirection: 'row' },
  box: { flex: 1, alignItems: 'center', justifyContent: 'center' },
  // Covers the boxes: a tap or a long press (paste) on them reaches the field.
  input: { ...StyleSheet.absoluteFill, opacity: 0 },
});
