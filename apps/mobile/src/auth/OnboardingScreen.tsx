import { useRef, useState } from 'react';
import {
  ScrollView,
  StatusBar,
  StyleSheet,
  useWindowDimensions,
  View,
  type NativeScrollEvent,
  type NativeSyntheticEvent,
} from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { onboardingCompleted, useAppDispatch } from '../app/store';
import { AppText, Button } from '../components';
import { useTranslation } from '../i18n';
import { useTheme } from '../theme';
import { AuthArt, type AuthArtKind } from './AuthArt';
import { Hero } from './AuthLayout';

const PAGES = [
  { art: 'book', title: 'onboarding.page1Title', body: 'onboarding.page1Body' },
  { art: 'call', title: 'onboarding.page2Title', body: 'onboarding.page2Body' },
] as const satisfies readonly {
  art: AuthArtKind;
  title: 'onboarding.page1Title' | 'onboarding.page2Title';
  body: 'onboarding.page1Body' | 'onboarding.page2Body';
}[];

/**
 * Onboarding (report EF-02, D1.1-01): two pages, "book a doctor" then "consult by voice call",
 * a page indicator and a "Get Started" button. Nothing about chat. Shown only once: finishing
 * saves "seen" on the device (see `device` in the store) and the auth navigator moves on by
 * itself. The button is there on both pages, so there is no separate "Skip".
 */
export function OnboardingScreen() {
  const theme = useTheme();
  const { t } = useTranslation();
  const dispatch = useAppDispatch();
  const insets = useSafeAreaInsets();
  const { width } = useWindowDimensions();
  const scroller = useRef<{ scrollTo: (options: { x: number; animated: boolean }) => void } | null>(
    null,
  );
  const [page, setPage] = useState(0);

  const goTo = (index: number) => {
    const next = Math.min(Math.max(index, 0), PAGES.length - 1);
    scroller.current?.scrollTo({ x: next * width, animated: true });
    setPage(next);
  };

  const onScrollEnd = (event: NativeSyntheticEvent<NativeScrollEvent>) => {
    setPage(Math.round(event.nativeEvent.contentOffset.x / width));
  };

  return (
    <View style={[styles.fill, { backgroundColor: theme.colors.surface }]}>
      <StatusBar barStyle="light-content" />
      <ScrollView
        ref={(node) => {
          scroller.current = node;
        }}
        testID="onboarding-pager"
        horizontal
        pagingEnabled
        showsHorizontalScrollIndicator={false}
        onMomentumScrollEnd={onScrollEnd}
        style={styles.fill}
      >
        {PAGES.map((item, index) => (
          <View
            key={item.art}
            style={[styles.page, { width, backgroundColor: theme.colors.primary }]}
            // Only the visible page is read by TalkBack.
            importantForAccessibility={index === page ? 'auto' : 'no-hide-descendants'}
            accessibilityElementsHidden={index !== page}
          >
            <Hero>
              <AuthArt kind={item.art} />
            </Hero>
            <View
              style={{
                backgroundColor: theme.colors.surface,
                borderTopLeftRadius: theme.radius.xl,
                borderTopRightRadius: theme.radius.xl,
                paddingHorizontal: theme.spacing.xl,
                paddingTop: theme.spacing.xl,
                gap: theme.spacing.md,
              }}
            >
              <AppText variant="title" align="center" accessibilityRole="header">
                {t(item.title)}
              </AppText>
              <AppText color="textSecondary" align="center">
                {t(item.body)}
              </AppText>
            </View>
          </View>
        ))}
      </ScrollView>

      <View
        style={{
          backgroundColor: theme.colors.surface,
          paddingHorizontal: theme.spacing.xl,
          paddingTop: theme.spacing.xl,
          paddingBottom: Math.max(insets.bottom, theme.spacing.lg) + theme.spacing.sm,
          gap: theme.spacing.xl,
        }}
      >
        <View
          testID="onboarding-indicator"
          accessible
          accessibilityRole="adjustable"
          accessibilityLabel={t('onboarding.pageIndicator', {
            current: page + 1,
            total: PAGES.length,
          })}
          accessibilityValue={{ min: 1, max: PAGES.length, now: page + 1 }}
          accessibilityActions={[{ name: 'increment' }, { name: 'decrement' }]}
          onAccessibilityAction={(event) =>
            goTo(page + (event.nativeEvent.actionName === 'increment' ? 1 : -1))
          }
          style={[styles.dots, { gap: theme.spacing.sm }]}
        >
          {PAGES.map((item, index) => (
            <View
              key={item.art}
              style={{
                width: index === page ? theme.sizes.dotActive : theme.sizes.dot,
                height: theme.sizes.dot,
                borderRadius: theme.radius.pill,
                backgroundColor: index === page ? theme.colors.primary : theme.colors.divider,
              }}
            />
          ))}
        </View>
        <Button
          title={t('onboarding.getStarted')}
          onPress={() => dispatch(onboardingCompleted())}
          testID="onboarding-start"
        />
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  fill: { flex: 1 },
  page: { flex: 1 },
  dots: { flexDirection: 'row', justifyContent: 'center' },
});
