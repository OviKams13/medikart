import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { useState } from 'react';
import { FlatList, Pressable, StatusBar, StyleSheet, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import type { AppStackParamList } from '../app/navigation/types';
import { useApiErrorMessage } from '../api';
import { AppText, Loader } from '../components';
import { useLocale, useTranslation } from '../i18n';
import { useTheme } from '../theme';
import { uniqueDoctors, useDoctorPages } from './api';
import { DoctorCard } from './DoctorCard';
import { StateMessage } from './StateMessage';
import { SymptomChips } from './SymptomChips';

export type DoctorsScreenProps = NativeStackScreenProps<AppStackParamList, 'Doctors'>;

const COLUMNS = 2;

/**
 * The full list (EF-11): "Doctors" title, the active filter visible in the chips (and changeable
 * there), 2-column grid, the next page of 20 loaded when the end approaches.
 */
export function DoctorsScreen({ navigation, route }: DoctorsScreenProps) {
  const theme = useTheme();
  const locale = useLocale();
  const { t } = useTranslation();
  const errorMessage = useApiErrorMessage();
  const [symptom, setSymptom] = useState<string | null>(route.params?.symptomCode ?? null);
  const list = useDoctorPages(['doctors', 'list', locale, symptom], '/doctors', {
    symptom: symptom ?? undefined,
  });
  const doctors = uniqueDoctors(list.data?.pages);
  const openDoctor = (doctorId: string) => navigation.navigate('DoctorProfile', { doctorId });

  const body = () => {
    if (list.isPending) {
      return <Loader testID="doctors-loading" accessibilityLabel={t('common.loading')} />;
    }
    if (list.isError && doctors.length === 0) {
      return (
        <StateMessage
          testID="doctors-error"
          message={errorMessage(list.error)}
          onRetry={() => list.refetch()}
        />
      );
    }
    if (doctors.length === 0) {
      return <StateMessage testID="doctors-empty" message={t('catalog.noDoctors')} />;
    }
    return (
      <FlatList
        testID="doctors-grid"
        data={doctors}
        numColumns={COLUMNS}
        keyExtractor={(doctor) => doctor.id}
        renderItem={({ item }) => (
          // Half the width each, so that a single card on the last line does not stretch.
          <View style={styles.cell}>
            <DoctorCard doctor={item} onPress={openDoctor} fill />
          </View>
        )}
        columnWrapperStyle={{ gap: theme.spacing.md }}
        contentContainerStyle={{ padding: theme.spacing.lg, gap: theme.spacing.md }}
        onEndReachedThreshold={0.5}
        onEndReached={() => {
          if (list.hasNextPage && !list.isFetchingNextPage && !list.isError) {
            list.fetchNextPage();
          }
        }}
        ListFooterComponent={
          list.isFetchingNextPage ? (
            <Loader testID="doctors-more" accessibilityLabel={t('catalog.loadingMore')} />
          ) : list.isError ? (
            <StateMessage
              testID="doctors-more-error"
              message={errorMessage(list.error)}
              onRetry={() => list.fetchNextPage()}
            />
          ) : undefined
        }
      />
    );
  };

  return (
    <SafeAreaView style={[styles.fill, { backgroundColor: theme.colors.background }]}>
      <StatusBar barStyle="dark-content" />
      <View style={[styles.row, { gap: theme.spacing.sm, padding: theme.spacing.sm }]}>
        <Pressable
          testID="doctors-back"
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
          {t('screens.doctors')}
        </AppText>
      </View>
      <SymptomChips selected={symptom} onSelect={setSymptom} />
      <View style={styles.fill}>{body()}</View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  fill: { flex: 1 },
  row: { flexDirection: 'row', alignItems: 'center' },
  center: { alignItems: 'center', justifyContent: 'center' },
  cell: { flex: 1, maxWidth: '50%' },
});
