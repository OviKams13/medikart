import { ScrollView, StyleSheet } from 'react-native';
import { Chip } from '../components';
import { useTranslation } from '../i18n';
import { useTheme } from '../theme';
import { useSymptoms } from './symptoms';

const ALL_EMOJI = '🔥';

export type SymptomChipsProps = {
  /** Code of the selected symptom, `null` for "All" (no filter). */
  selected: string | null;
  onSelect: (code: string | null) => void;
};

/**
 * The symptom filter (EF-09): "All" first, then the symptoms of the server, in one scrolling row
 * (never truncated, D1.1-09). While they load, or if they cannot be loaded, "All" stays usable:
 * the doctors never wait for the chips.
 */
export function SymptomChips({ selected, onSelect }: SymptomChipsProps) {
  const theme = useTheme();
  const { t } = useTranslation();
  const { data } = useSymptoms();
  const all = t('catalog.allSymptoms');
  return (
    <ScrollView
      testID="symptom-chips"
      horizontal
      showsHorizontalScrollIndicator={false}
      style={styles.row}
      contentContainerStyle={{ gap: theme.spacing.sm, paddingHorizontal: theme.spacing.lg }}
    >
      <Chip
        testID="chip-all"
        label={`${ALL_EMOJI} ${all}`}
        accessibilityLabel={all}
        selected={selected === null}
        onPress={() => onSelect(null)}
      />
      {data?.map((symptom) => (
        <Chip
          key={symptom.code}
          testID={`chip-${symptom.code}`}
          label={symptom.emoji ? `${symptom.emoji} ${symptom.label}` : symptom.label}
          accessibilityLabel={symptom.label}
          selected={selected === symptom.code}
          onPress={() => onSelect(symptom.code)}
        />
      ))}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  // Without it the row would take all the height left in a column.
  row: { flexGrow: 0 },
});
