import { formatFee, formatRating, type DoctorSummaryResponse } from '@medikart/shared';
import { Image, Pressable, StyleSheet, View } from 'react-native';
import { AppText, getInitials } from '../components';
import { useLocale, useTranslation } from '../i18n';
import { useTheme } from '../theme';

export type DoctorCardProps = {
  doctor: DoctorSummaryResponse;
  onPress: (doctorId: string) => void;
  /**
   * `tile`: photo above the text (home row and grid). `row`: photo beside the text (search
   * results).
   */
  layout?: 'tile' | 'row';
  /** `tile` only: take the width the list gives instead of the fixed width of the home row. */
  fill?: boolean;
};

/**
 * The doctor card (D1.1-12): name, specialty, rating and fee. "New" without a rating (D1.2-05).
 * Without a photo, the initials.
 */
export function DoctorCard({ doctor, onPress, layout = 'tile', fill = false }: DoctorCardProps) {
  const theme = useTheme();
  const locale = useLocale();
  const { t } = useTranslation();

  const name = t('catalog.doctorName', { name: doctor.fullName });
  const fee = formatFee(doctor.fee, locale);
  const rating =
    doctor.ratingAvg == null ? t('catalog.newDoctor') : formatRating(doctor.ratingAvg, locale);
  const spokenRating = doctor.ratingAvg == null ? rating : t('catalog.ratingLabel', { rating });
  const row = layout === 'row';

  const photo = {
    backgroundColor: theme.colors.primarySoft,
    borderRadius: theme.radius.md,
    ...(row
      ? { width: theme.sizes.avatar.lg, height: theme.sizes.avatar.lg }
      : { height: theme.sizes.doctorCard.photo, alignSelf: 'stretch' as const }),
  };

  return (
    <Pressable
      testID={`doctor-card-${doctor.id}`}
      onPress={() => onPress(doctor.id)}
      accessibilityRole="button"
      accessibilityLabel={[name, doctor.specialty.label, spokenRating, fee].join(', ')}
      style={[
        row ? [styles.row, { gap: theme.spacing.md }] : { gap: theme.spacing.sm },
        !row && !fill && { width: theme.sizes.doctorCard.width },
        fill && styles.fill,
        {
          backgroundColor: theme.colors.surface,
          borderRadius: theme.radius.lg,
          borderWidth: theme.sizes.borderWidth,
          borderColor: theme.colors.divider,
          padding: theme.spacing.sm,
        },
      ]}
    >
      {doctor.photoUrl ? (
        <Image source={{ uri: doctor.photoUrl }} accessibilityIgnoresInvertColors style={photo} />
      ) : (
        <View style={[photo, styles.center]}>
          <AppText variant="title" color="primary" maxFontSizeMultiplier={1.2}>
            {getInitials(doctor.fullName)}
          </AppText>
        </View>
      )}
      <View style={row ? styles.fill : undefined}>
        <AppText variant="bodyStrong" numberOfLines={2}>
          {name}
        </AppText>
        <AppText variant="caption" color="textSecondary" numberOfLines={1}>
          {doctor.specialty.label}
        </AppText>
        <View style={[styles.row, styles.between, { gap: theme.spacing.xs }]}>
          <AppText variant="caption" testID={`doctor-rating-${doctor.id}`}>
            <AppText variant="caption" color="star">
              {'★ '}
            </AppText>
            {rating}
          </AppText>
          <AppText variant="label" testID={`doctor-fee-${doctor.id}`}>
            {fee}
          </AppText>
        </View>
      </View>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  row: { flexDirection: 'row', alignItems: 'center' },
  between: { justifyContent: 'space-between', flexWrap: 'wrap' },
  center: { alignItems: 'center', justifyContent: 'center' },
  fill: { flex: 1 },
});
