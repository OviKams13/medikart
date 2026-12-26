import { Image, StyleSheet, View } from 'react-native';
import { useTheme } from '../theme';
import { AppText } from './AppText';
import { getInitials } from './Avatar';

export type DoctorHeaderProps = {
  /** Photo URL. Without it, the initials of `initialsName`. */
  photoUrl?: string | null;
  /** Shown name, already translated ("Dr. ..."). */
  name: string;
  /** Name used for the initials, without the title. */
  initialsName: string;
  /** Specialty, or specialty and clinic. */
  subtitle: string;
  /** Rating to show ("4,8", or "New"). */
  rating: string;
  /** Screen reader text of the rating (translated by the caller). */
  ratingAccessibilityLabel: string;
  /** Screen reader text of the photo (translated by the caller). */
  photoAccessibilityLabel: string;
};

/**
 * The doctor header block (D1.1-20): large photo, name, specialty and clinic, rating. Shared by the
 * doctor profile (6.13) and the appointment detail (9.3).
 */
export function DoctorHeader({
  photoUrl,
  name,
  initialsName,
  subtitle,
  rating,
  ratingAccessibilityLabel,
  photoAccessibilityLabel,
}: DoctorHeaderProps) {
  const theme = useTheme();
  const photo = {
    height: theme.sizes.doctorHeader.photo,
    alignSelf: 'stretch' as const,
    borderRadius: theme.radius.lg,
    backgroundColor: theme.colors.primarySoft,
  };

  return (
    <View style={{ gap: theme.spacing.md }}>
      {photoUrl ? (
        <Image
          testID="doctor-header-photo"
          source={{ uri: photoUrl }}
          accessible
          accessibilityIgnoresInvertColors
          accessibilityLabel={photoAccessibilityLabel}
          style={photo}
        />
      ) : (
        <View
          testID="doctor-header-initials"
          accessible
          accessibilityRole="image"
          accessibilityLabel={photoAccessibilityLabel}
          style={[photo, styles.center]}
        >
          <AppText variant="title" color="primary" maxFontSizeMultiplier={1.2}>
            {getInitials(initialsName)}
          </AppText>
        </View>
      )}
      <View style={[styles.row, { gap: theme.spacing.md }]}>
        <View style={styles.fill}>
          <AppText variant="heading" accessibilityRole="header">
            {name}
          </AppText>
          <AppText color="textSecondary">{subtitle}</AppText>
        </View>
        <AppText
          variant="bodyStrong"
          testID="doctor-header-rating"
          accessibilityLabel={ratingAccessibilityLabel}
        >
          <AppText variant="bodyStrong" color="star">
            {'★ '}
          </AppText>
          {rating}
        </AppText>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  fill: { flex: 1 },
  row: { flexDirection: 'row', alignItems: 'center' },
  center: { alignItems: 'center', justifyContent: 'center' },
});
