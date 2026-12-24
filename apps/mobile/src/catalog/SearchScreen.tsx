import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { useState } from 'react';
import {
  FlatList,
  Keyboard,
  Pressable,
  StatusBar,
  StyleSheet,
  TextInput,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import type { AppStackParamList } from '../app/navigation/types';
import {
  recentSearchesCleared,
  searchSubmitted,
  useAppDispatch,
  useAppSelector,
} from '../app/store';
import { useApiErrorMessage } from '../api';
import { AppText, Loader } from '../components';
import { useTranslation } from '../i18n';
import { useTheme } from '../theme';
import { uniqueDoctors } from './api';
import { DoctorCard } from './DoctorCard';
import {
  MAX_SEARCH_LENGTH,
  MIN_SEARCH_LENGTH,
  SEARCH_DEBOUNCE_MS,
  tidyQuery,
  useDoctorSearch,
} from './search';
import { StateMessage } from './StateMessage';
import { useDebouncedValue } from './useDebouncedValue';

export type SearchScreenProps = NativeStackScreenProps<AppStackParamList, 'Search'>;

/**
 * Doctor search (EF-10): autofocused field, results 300 ms after the last key from 2 characters,
 * and the recent searches otherwise. A search is remembered when it is validated: the keyboard's
 * search key, or a result opened.
 */
export function SearchScreen({ navigation }: SearchScreenProps) {
  const theme = useTheme();
  const { t } = useTranslation();
  const errorMessage = useApiErrorMessage();
  const dispatch = useAppDispatch();
  const recent = useAppSelector((state) => state.search.recent);

  const [typed, setTyped] = useState('');
  const current = tidyQuery(typed);
  const debounced = useDebouncedValue(current, SEARCH_DEBOUNCE_MS);
  const results = useDoctorSearch(debounced);

  const searching = current.length >= MIN_SEARCH_LENGTH;
  // The typed text has not been searched yet: the results on screen would be the previous ones.
  const waiting = searching && (debounced !== current || results.isPending);
  const doctors = uniqueDoctors(results.data?.pages);
  const target = { width: theme.sizes.minTouchTarget, height: theme.sizes.minTouchTarget };

  const openDoctor = (doctorId: string) => {
    dispatch(searchSubmitted(debounced));
    navigation.navigate('DoctorProfile', { doctorId });
  };

  const body = () => {
    if (!searching) {
      return (
        <View style={{ padding: theme.spacing.lg }}>
          {recent.length > 0 ? (
            <View style={[styles.row, styles.between]}>
              <AppText variant="bodyStrong" accessibilityRole="header">
                {t('catalog.recentSearches')}
              </AppText>
              <Pressable
                testID="search-clear-recent"
                onPress={() => dispatch(recentSearchesCleared())}
                accessibilityRole="button"
                accessibilityLabel={t('catalog.clearRecent')}
                style={[styles.center, { minHeight: theme.sizes.minTouchTarget }]}
              >
                <AppText variant="label" color="primary">
                  {t('catalog.clear')}
                </AppText>
              </Pressable>
            </View>
          ) : null}
          {recent.map((query) => (
            <Pressable
              key={query}
              testID={`recent-${query}`}
              onPress={() => {
                setTyped(query);
                dispatch(searchSubmitted(query));
              }}
              accessibilityRole="button"
              accessibilityLabel={t('catalog.recentItem', { query })}
              style={[styles.line, { minHeight: theme.sizes.minTouchTarget }]}
            >
              <AppText>{query}</AppText>
            </Pressable>
          ))}
          <StateMessage testID="search-hint" message={t('catalog.typeToSearch')} />
        </View>
      );
    }
    if (waiting) {
      return <Loader testID="search-loading" accessibilityLabel={t('common.loading')} />;
    }
    if (results.isError && doctors.length === 0) {
      return (
        <StateMessage
          testID="search-error"
          message={errorMessage(results.error)}
          onRetry={() => results.refetch()}
        />
      );
    }
    if (doctors.length === 0) {
      return (
        <StateMessage
          testID="search-empty"
          message={t('catalog.noResults', { query: debounced })}
        />
      );
    }
    return (
      <FlatList
        testID="search-results"
        data={doctors}
        keyExtractor={(doctor) => doctor.id}
        keyboardShouldPersistTaps="handled"
        renderItem={({ item }) => <DoctorCard doctor={item} layout="row" onPress={openDoctor} />}
        contentContainerStyle={{ padding: theme.spacing.lg, gap: theme.spacing.md }}
        onEndReachedThreshold={0.5}
        onEndReached={() => {
          if (results.hasNextPage && !results.isFetchingNextPage && !results.isError) {
            results.fetchNextPage();
          }
        }}
        ListFooterComponent={
          results.isFetchingNextPage ? (
            <Loader accessibilityLabel={t('catalog.loadingMore')} />
          ) : results.isError ? (
            <StateMessage
              testID="search-more-error"
              message={errorMessage(results.error)}
              onRetry={() => results.fetchNextPage()}
            />
          ) : undefined
        }
      />
    );
  };

  return (
    <SafeAreaView
      edges={['top', 'left', 'right']}
      style={[styles.fill, { backgroundColor: theme.colors.primary }]}
    >
      <StatusBar barStyle="light-content" />
      <View style={{ padding: theme.spacing.lg }}>
        <View
          style={[
            styles.row,
            {
              backgroundColor: theme.colors.surface,
              borderRadius: theme.radius.md,
              paddingHorizontal: theme.spacing.xs,
              gap: theme.spacing.xs,
            },
          ]}
        >
          <Pressable
            testID="search-back"
            onPress={() => navigation.goBack()}
            accessibilityRole="button"
            accessibilityLabel={t('common.back')}
            style={[styles.center, target]}
          >
            <AppText variant="title">←</AppText>
          </Pressable>
          <TextInput
            testID="search-input"
            autoFocus
            value={typed}
            onChangeText={setTyped}
            onSubmitEditing={() => {
              if (searching) dispatch(searchSubmitted(current));
              Keyboard.dismiss();
            }}
            returnKeyType="search"
            autoCorrect={false}
            autoCapitalize="none"
            maxLength={MAX_SEARCH_LENGTH}
            maxFontSizeMultiplier={theme.maxFontSizeMultiplier}
            placeholder={t('catalog.searchPlaceholder')}
            placeholderTextColor={theme.colors.textSecondary}
            accessibilityLabel={t('catalog.searchFieldLabel')}
            style={[
              theme.typography.body,
              styles.fill,
              { minHeight: theme.sizes.inputHeight, color: theme.colors.text },
            ]}
          />
          {typed !== '' ? (
            <Pressable
              testID="search-clear-field"
              onPress={() => setTyped('')}
              accessibilityRole="button"
              accessibilityLabel={t('catalog.clearField')}
              style={[styles.center, target]}
            >
              <AppText color="textSecondary">✕</AppText>
            </Pressable>
          ) : null}
        </View>
      </View>
      <View style={[styles.fill, { backgroundColor: theme.colors.background }]}>{body()}</View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  fill: { flex: 1 },
  row: { flexDirection: 'row', alignItems: 'center' },
  between: { justifyContent: 'space-between' },
  center: { alignItems: 'center', justifyContent: 'center' },
  line: { justifyContent: 'center' },
});
