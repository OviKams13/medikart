import { formatFee, formatRating, type DoctorProfileResponse } from '@medikart/shared';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { useState } from 'react';
import { Pressable, ScrollView, StatusBar, StyleSheet, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import type { AppStackParamList } from '../app/navigation/types';
import { useApiErrorMessage } from '../api';
import { AppText, Button, DoctorHeader, Loader } from '../components';
import { useLocale, useTranslation } from '../i18n';
import { useTheme } from '../theme';
import { useDoctorProfile } from './api';
import { EmergencyNotice } from './EmergencyNotice';
import { StateMessage } from './StateMessage';

export type DoctorProfileScreenProps = NativeStackScreenProps<AppStackParamList, 'DoctorProfile'>;

/** A longer presentation starts folded, with "Read more". A shorter one is always shown in full. */
export const ABOUT_PREVIEW_LENGTH = 160;
const ABOUT_PREVIEW_LINES = 3;

/**
 * The doctor profile (EF-12): header (photo, name, specialty, clinic, rating), four indicators from
 * the server, presentation, fee, and the fixed "Book appointment" button.
 */
export function DoctorProfileScreen({ navigation, route }: DoctorProfileScreenProps) {
  const theme = useTheme();
  const { t } = useTranslation();
  const errorMessage = useApiErrorMessage();
  const { doctorId } = route.params;
  const profile = useDoctorProfile(doctorId);

  const body = () => {
    if (profile.data) {
      return <ProfileContent doctor={profile.data} />;
    }
    if (profile.isPending) {
      return <Loader testID="profile-loading" accessibilityLabel={t('common.loading')} />;
    }
    return (
      <StateMessage
        testID="profile-error"
        message={errorMessage(profile.error)}
        onRetry={() => profile.refetch()}
      />
    );
  };

  return (
    <SafeAreaView style={[styles.fill, { backgroundColor: theme.colors.background }]}>
      <StatusBar barStyle="dark-content" />
      <View style={[styles.row, { gap: theme.spacing.sm, padding: theme.spacing.sm }]}>
        <Pressable
          testID="profile-back"
          onPress={() => navigation.goBack()}
          accessibilityRole="button"
          accessibilityLabel={t('common.back')}
          style={[
            styles.center,
            { width: theme.sizes.minTouchTarget, height: theme.sizes.minTouchTarget },
          ]}
        >
          <AppText variant="title">←</AppText>
        </Pressable>
        <AppText variant="heading" accessibilityRole="header">
          {t('screens.doctorProfile')}
        </AppText>
      </View>
      <View style={styles.fill}>{body()}</View>
      <View style={{ padding: theme.spacing.lg, gap: theme.spacing.sm }}>
        <EmergencyNotice />
        {profile.data ? (
          <Button
            testID="profile-book"
            title={t('doctorProfile.book')}
            // Booking itself is point 8: this only opens its route.
            onPress={() => navigation.navigate('BookingStep1', { doctorId })}
          />
        ) : null}
      </View>
    </SafeAreaView>
  );
}

function ProfileContent({ doctor }: { doctor: DoctorProfileResponse }) {
  const theme = useTheme();
  const locale = useLocale();
  const { t } = useTranslation();

  const name = t('catalog.doctorName', { name: doctor.fullName });
  const unrated = doctor.ratingAvg == null;
  const rating =
    doctor.ratingAvg == null ? t('catalog.newDoctor') : formatRating(doctor.ratingAvg, locale);

  return (
    <ScrollView
      testID="profile-content"
      contentContainerStyle={{ paddingHorizontal: theme.spacing.lg, gap: theme.spacing.xl }}
    >
      <DoctorHeader
        photoUrl={doctor.photoUrl}
        name={name}
        initialsName={doctor.fullName}
        subtitle={[doctor.specialty.label, doctor.clinic?.name].filter(Boolean).join(' | ')}
        rating={rating}
        ratingAccessibilityLabel={unrated ? rating : t('catalog.ratingLabel', { rating })}
        photoAccessibilityLabel={t('doctorProfile.photoLabel', { name })}
      />
      <View style={[styles.stats, { gap: theme.spacing.sm }]}>
        <Stat id="patients" icon="👥" value={String(doctor.patientsCount)} />
        <Stat
          id="experience"
          icon="📈"
          value={doctor.yearsExperience == null ? null : String(doctor.yearsExperience)}
        />
        <Stat id="rating" icon="★" value={rating} />
        <Stat id="reviews" icon="💬" value={String(doctor.reviewsCount)} />
      </View>
      {doctor.about ? <About text={doctor.about} /> : null}
      <View style={[styles.row, styles.between, { gap: theme.spacing.sm }]}>
        <AppText variant="bodyStrong">{t('doctorProfile.fee')}</AppText>
        <AppText variant="heading" color="primary" testID="profile-fee">
          {formatFee(doctor.fee, locale)}
        </AppText>
      </View>
    </ScrollView>
  );
}

type StatProps = {
  id: 'patients' | 'experience' | 'rating' | 'reviews';
  icon: string;
  /** `null`: the doctor has not given it. */
  value: string | null;
};

function Stat({ id, icon, value }: StatProps) {
  const theme = useTheme();
  const { t } = useTranslation();
  const label = t(`doctorProfile.${id}`);
  const size = theme.sizes.doctorHeader.statIcon;
  return (
    <View
      testID={`profile-stat-${id}`}
      accessible
      accessibilityLabel={t('doctorProfile.stat', {
        label,
        value: value ?? t('doctorProfile.notProvided'),
      })}
      style={[styles.stat, { gap: theme.spacing.xs }]}
    >
      <View
        style={[
          styles.center,
          {
            width: size,
            height: size,
            borderRadius: theme.radius.pill,
            backgroundColor: theme.colors.primarySoft,
          },
        ]}
      >
        <AppText color="primary" maxFontSizeMultiplier={1.2}>
          {icon}
        </AppText>
      </View>
      <AppText variant="bodyStrong">{value ?? '—'}</AppText>
      <AppText variant="caption" color="textSecondary" align="center">
        {label}
      </AppText>
    </View>
  );
}

function About({ text }: { text: string }) {
  const theme = useTheme();
  const { t } = useTranslation();
  const [open, setOpen] = useState(false);
  const long = text.length > ABOUT_PREVIEW_LENGTH;

  return (
    <View style={{ gap: theme.spacing.sm }}>
      <AppText variant="heading" accessibilityRole="header">
        {t('doctorProfile.about')}
      </AppText>
      <AppText
        testID="profile-about"
        color="textSecondary"
        numberOfLines={long && !open ? ABOUT_PREVIEW_LINES : undefined}
      >
        {text}
      </AppText>
      {long ? (
        <Pressable
          testID="profile-read-more"
          onPress={() => setOpen(!open)}
          accessibilityRole="button"
          accessibilityState={{ expanded: open }}
          style={[styles.start, { minHeight: theme.sizes.minTouchTarget }]}
        >
          <AppText variant="label" color="primary">
            {open ? t('doctorProfile.showLess') : t('doctorProfile.readMore')}
          </AppText>
        </Pressable>
      ) : null}
    </View>
  );
}

const styles = StyleSheet.create({
  fill: { flex: 1 },
  row: { flexDirection: 'row', alignItems: 'center' },
  between: { justifyContent: 'space-between', flexWrap: 'wrap' },
  center: { alignItems: 'center', justifyContent: 'center' },
  start: { alignSelf: 'flex-start', justifyContent: 'center' },
  stats: { flexDirection: 'row' },
  stat: { flex: 1, alignItems: 'center' },
});
