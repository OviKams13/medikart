import type { CountryCode } from 'libphonenumber-js/max';
import { useMemo, useState } from 'react';
import { FlatList, Modal, Pressable, StyleSheet, View } from 'react-native';
import { AppText, ScreenContainer, TextField } from '../components';
import { useLocale, useTranslation } from '../i18n';
import { useTheme } from '../theme';
import { filterCountries, listCountries, type Country } from './countries';

export type CountryPickerProps = {
  visible: boolean;
  selected: CountryCode;
  onSelect: (country: CountryCode) => void;
  onClose: () => void;
};

/**
 * Full-screen list of countries with a search field (report EF-03): the DRC comes first, then the
 * others by name. Searching works on the name and on the dial code (`congo`, `243`, `+33`).
 */
export function CountryPicker({ visible, selected, onSelect, onClose }: CountryPickerProps) {
  const theme = useTheme();
  const { t } = useTranslation();
  const language = useLocale();
  const [query, setQuery] = useState('');
  const countries = useMemo(() => listCountries(language), [language]);
  const shown = useMemo(() => filterCountries(countries, query), [countries, query]);

  const close = () => {
    setQuery('');
    onClose();
  };
  const choose = (code: CountryCode) => {
    setQuery('');
    onSelect(code);
  };

  return (
    <Modal visible={visible} animationType="slide" onRequestClose={close} statusBarTranslucent>
      <ScreenContainer>
        <View style={[styles.header, { marginBottom: theme.spacing.lg }]}>
          <AppText variant="title" accessibilityRole="header" style={styles.fill}>
            {t('countryPicker.title')}
          </AppText>
          <Pressable
            testID="country-picker-close"
            onPress={close}
            accessibilityRole="button"
            accessibilityLabel={t('countryPicker.close')}
            style={[
              styles.close,
              { minWidth: theme.sizes.minTouchTarget, minHeight: theme.sizes.minTouchTarget },
            ]}
          >
            <AppText variant="heading" importantForAccessibility="no">
              ✕
            </AppText>
          </Pressable>
        </View>
        <TextField
          testID="country-picker-search"
          label={t('countryPicker.search')}
          value={query}
          onChangeText={setQuery}
          autoCorrect={false}
          autoCapitalize="none"
        />
        <FlatList
          testID="country-picker-list"
          data={shown}
          keyExtractor={(country) => country.code}
          keyboardShouldPersistTaps="handled"
          initialNumToRender={20}
          style={{ marginTop: theme.spacing.md }}
          ListEmptyComponent={
            <AppText color="textSecondary" style={{ paddingVertical: theme.spacing.lg }}>
              {t('countryPicker.empty')}
            </AppText>
          }
          renderItem={({ item }) => (
            <CountryRow country={item} selected={item.code === selected} onPress={choose} />
          )}
        />
      </ScreenContainer>
    </Modal>
  );
}

function CountryRow({
  country,
  selected,
  onPress,
}: {
  country: Country;
  selected: boolean;
  onPress: (code: CountryCode) => void;
}) {
  const theme = useTheme();
  return (
    <Pressable
      testID={`country-${country.code}`}
      onPress={() => onPress(country.code)}
      accessibilityRole="button"
      accessibilityLabel={`${country.name} ${country.dialCode}`}
      accessibilityState={{ selected }}
      style={[
        styles.row,
        {
          minHeight: theme.sizes.minTouchTarget + theme.spacing.xs,
          gap: theme.spacing.md,
          borderBottomWidth: theme.sizes.borderWidth,
          borderBottomColor: theme.colors.divider,
        },
      ]}
    >
      <AppText importantForAccessibility="no" style={{ width: theme.sizes.flag }}>
        {country.flag}
      </AppText>
      <AppText style={styles.fill} variant={selected ? 'bodyStrong' : 'body'}>
        {country.name}
      </AppText>
      <AppText color="textSecondary">{country.dialCode}</AppText>
      {selected ? (
        <AppText color="primary" importantForAccessibility="no">
          ✓
        </AppText>
      ) : null}
    </Pressable>
  );
}

const styles = StyleSheet.create({
  fill: { flex: 1 },
  header: { flexDirection: 'row', alignItems: 'center' },
  close: { alignItems: 'center', justifyContent: 'center' },
  row: { flexDirection: 'row', alignItems: 'center' },
});
