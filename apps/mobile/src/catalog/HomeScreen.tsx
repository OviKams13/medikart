import { useIsFocused } from '@react-navigation/native';
import type { CompositeScreenProps } from '@react-navigation/native';
import type { BottomTabScreenProps } from '@react-navigation/bottom-tabs';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { useState } from 'react';
import { FlatList, Pressable, ScrollView, StatusBar, StyleSheet, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import type { AppStackParamList, TabParamList } from '../app/navigation/types';
import { useApiErrorMessage } from '../api';
import { AppText, Avatar, Loader } from '../components';
import { useTranslation } from '../i18n';
import { useTheme } from '../theme';
import { useMyAccount, useTopDoctors } from './api';
import { DoctorCard } from './DoctorCard';
import { EmergencyNotice } from './EmergencyNotice';
import { StateMessage } from './StateMessage';
import { SymptomChips } from './SymptomChips';

export type HomeScreenProps = CompositeScreenProps<
  BottomTabScreenProps<TabParamList, 'Home'>,
  NativeStackScreenProps<AppStackParamList>
>;

/**
 * Home (EF-08): greeting, search, symptom chips, the Top Doctors row and the emergency notice (6.14).
 * The next-appointment card (8.11) and the bell badge (10.10) come with their points.
 */
export function HomeScreen({ navigation }: HomeScreenProps) {
  const theme = useTheme();
  const { t } = useTranslation();
  const errorMessage = useApiErrorMessage();
  // The blue header needs light status bar icons, only while this tab is the visible one.
  const focused = useIsFocused();
  const [symptom, setSymptom] = useState<string | null>(null);
  const account = useMyAccount();
  const doctors = useTopDoctors(symptom);

  const name = account.data?.displayName ?? '';
  const openDoctor = (doctorId: string) => navigation.navigate('DoctorProfile', { doctorId });
  const target = { width: theme.sizes.minTouchTarget, height: theme.sizes.minTouchTarget };

  return (
    <SafeAreaView
      edges={['top', 'left', 'right']}
      style={[styles.fill, { backgroundColor: theme.colors.primary }]}
    >
      {focused ? <StatusBar barStyle="light-content" /> : null}
      <View style={{ padding: theme.spacing.lg, gap: theme.spacing.lg }}>
        <View style={[styles.row, { gap: theme.spacing.md }]}>
          <Avatar
            testID="home-avatar"
            uri={account.data?.photoUrl}
            name={name}
            accessibilityLabel={t('catalog.avatarLabel')}
          />
          <View style={styles.fill}>
            <AppText variant="label" color="onPrimary">
              {t('catalog.greeting')}
            </AppText>
            {name ? (
              <AppText variant="heading" color="onPrimary" numberOfLines={1} testID="home-name">
                {name}
              </AppText>
            ) : null}
          </View>
          <Pressable
            testID="home-notifications"
            onPress={() => navigation.navigate('Notifications')}
            accessibilityRole="button"
            accessibilityLabel={t('screens.notifications')}
            style={[styles.center, target]}
          >
            <AppText variant="title" color="onPrimary">
              🔔
            </AppText>
          </Pressable>
        </View>
        <Pressable
          testID="home-search"
          onPress={() => navigation.navigate('Search')}
          accessibilityRole="search"
          accessibilityLabel={t('catalog.searchPlaceholder')}
          style={[
            styles.row,
            {
              gap: theme.spacing.sm,
              minHeight: theme.sizes.inputHeight,
              paddingHorizontal: theme.spacing.lg,
              borderRadius: theme.radius.md,
              borderWidth: theme.sizes.borderWidth,
              borderColor: theme.colors.onPrimary,
            },
          ]}
        >
          <AppText color="onPrimary">🔍</AppText>
          <AppText color="onPrimary">{t('catalog.searchPlaceholder')}</AppText>
        </Pressable>
      </View>

      <ScrollView
        style={{ backgroundColor: theme.colors.background }}
        contentContainerStyle={{ paddingVertical: theme.spacing.lg, gap: theme.spacing.lg }}
      >
        <SymptomChips selected={symptom} onSelect={setSymptom} />

        <View style={[styles.row, styles.between, { paddingHorizontal: theme.spacing.lg }]}>
          <AppText variant="heading" accessibilityRole="header">
            {t('catalog.topDoctors')}
          </AppText>
          <Pressable
            testID="home-see-all"
            onPress={() =>
              navigation.navigate('Doctors', symptom ? { symptomCode: symptom } : undefined)
            }
            accessibilityRole="button"
            accessibilityLabel={t('catalog.seeAllDoctors')}
            style={[styles.center, { minHeight: theme.sizes.minTouchTarget }]}
          >
            <AppText variant="label" color="primary">
              {t('catalog.seeAll')}
            </AppText>
          </Pressable>
        </View>

        {doctors.isPending ? (
          <Loader testID="home-loading" accessibilityLabel={t('common.loading')} />
        ) : doctors.isError ? (
          <StateMessage
            testID="home-error"
            message={errorMessage(doctors.error)}
            onRetry={() => doctors.refetch()}
          />
        ) : doctors.data.items.length === 0 ? (
          <StateMessage testID="home-empty" message={t('catalog.noDoctors')} />
        ) : (
          <FlatList
            testID="home-top-doctors"
            horizontal
            showsHorizontalScrollIndicator={false}
            data={doctors.data.items}
            keyExtractor={(doctor) => doctor.id}
            renderItem={({ item }) => <DoctorCard doctor={item} onPress={openDoctor} />}
            contentContainerStyle={{ gap: theme.spacing.md, paddingHorizontal: theme.spacing.lg }}
          />
        )}

        <View style={{ paddingHorizontal: theme.spacing.lg }}>
          <EmergencyNotice />
        </View>
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  fill: { flex: 1 },
  row: { flexDirection: 'row', alignItems: 'center' },
  between: { justifyContent: 'space-between' },
  center: { alignItems: 'center', justifyContent: 'center' },
});
