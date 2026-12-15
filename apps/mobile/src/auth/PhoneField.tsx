import { StyleSheet, TextInput as RNTextInput, View } from 'react-native';
import { Pressable } from 'react-native';
import { AppText } from '../components';
import { useTheme } from '../theme';
import type { Country } from './countries';

export type PhoneFieldProps = {
  label: string;
  placeholder: string;
  value: string;
  onChangeText: (text: string) => void;
  onBlur?: () => void;
  /** Already translated error, shown under the field. */
  error?: string;
  country: Country;
  /** Screen reader text of the country button (country, code, and what it does). */
  countryAccessibilityLabel: string;
  onCountryPress: () => void;
  editable?: boolean;
};

/**
 * The number field of the login: a country button (flag and dial code) and the local number, in
 * one bordered box like `TextField` (same border, radius and height). Error line below.
 */
export function PhoneField({
  label,
  placeholder,
  value,
  onChangeText,
  onBlur,
  error,
  country,
  countryAccessibilityLabel,
  onCountryPress,
  editable = true,
}: PhoneFieldProps) {
  const theme = useTheme();
  return (
    <View>
      <AppText variant="label" style={{ marginBottom: theme.spacing.xs }}>
        {label}
      </AppText>
      <View
        style={[
          styles.box,
          {
            minHeight: theme.sizes.inputHeight,
            borderRadius: theme.radius.md,
            borderWidth: theme.sizes.borderWidth,
            borderColor: error ? theme.colors.danger : theme.colors.borderStrong,
            backgroundColor: theme.colors.surface,
          },
        ]}
      >
        <Pressable
          testID="login-country-button"
          onPress={onCountryPress}
          accessibilityRole="button"
          accessibilityLabel={countryAccessibilityLabel}
          style={[
            styles.country,
            {
              minHeight: theme.sizes.minTouchTarget,
              paddingHorizontal: theme.spacing.md,
              gap: theme.spacing.xs,
              borderEndWidth: theme.sizes.borderWidth,
              borderEndColor: theme.colors.divider,
            },
          ]}
        >
          <AppText importantForAccessibility="no">{country.flag}</AppText>
          <AppText variant="bodyStrong" importantForAccessibility="no">
            {country.dialCode}
          </AppText>
          <AppText color="textSecondary" importantForAccessibility="no">
            ▾
          </AppText>
        </Pressable>
        <RNTextInput
          testID="login-phone-input"
          accessibilityLabel={label}
          accessibilityHint={error}
          value={value}
          onChangeText={onChangeText}
          onBlur={onBlur}
          editable={editable}
          placeholder={placeholder}
          placeholderTextColor={theme.colors.textSecondary}
          keyboardType="phone-pad"
          autoComplete="tel-national"
          textContentType="telephoneNumber"
          allowFontScaling
          maxFontSizeMultiplier={theme.maxFontSizeMultiplier}
          style={[
            theme.typography.body,
            styles.input,
            { color: theme.colors.text, paddingHorizontal: theme.spacing.md },
          ]}
        />
      </View>
      {error ? (
        <AppText
          testID="login-phone-error"
          variant="caption"
          color="danger"
          accessibilityRole="alert"
          style={{ marginTop: theme.spacing.xs }}
        >
          {error}
        </AppText>
      ) : null}
    </View>
  );
}

const styles = StyleSheet.create({
  box: { flexDirection: 'row', alignItems: 'stretch' },
  country: { flexDirection: 'row', alignItems: 'center' },
  input: { flex: 1, includeFontPadding: false },
});
