import type { ReactNode } from 'react';
import { ScrollView, StatusBar, StyleSheet, View } from 'react-native';
import { SafeAreaView, useSafeAreaInsets } from 'react-native-safe-area-context';
import { useTheme } from '../theme';

/** The blue area shared by the first screens: illustration on top, white rounded sheet below (5.7, 5.9). */
export function HeroBackground({ children }: { children: ReactNode }) {
  const theme = useTheme();
  return (
    <View style={[styles.fill, { backgroundColor: theme.colors.primary }]}>
      <StatusBar barStyle="light-content" />
      {children}
    </View>
  );
}

/** Top safe area + the illustration, centered in the space the sheet leaves. */
export function Hero({ children }: { children: ReactNode }) {
  const theme = useTheme();
  return (
    <SafeAreaView edges={['top']} style={[styles.hero, { minHeight: theme.sizes.heroMin }]}>
      <View style={[styles.hero, styles.center, { padding: theme.spacing.lg }]}>{children}</View>
    </SafeAreaView>
  );
}

/** White card with rounded top corners. Its bottom padding keeps clear of the gesture bar. */
export function Sheet({ children }: { children: ReactNode }) {
  const theme = useTheme();
  const insets = useSafeAreaInsets();
  return (
    <View
      style={{
        backgroundColor: theme.colors.surface,
        borderTopLeftRadius: theme.radius.xl,
        borderTopRightRadius: theme.radius.xl,
        paddingHorizontal: theme.spacing.xl,
        paddingTop: theme.spacing.xl,
        paddingBottom: Math.max(insets.bottom, theme.spacing.lg) + theme.spacing.sm,
        gap: theme.spacing.lg,
      }}
    >
      {children}
    </View>
  );
}

/**
 * Layout of the login screen: the whole screen scrolls, so a large font size or the keyboard
 * never hides the form (the Android window resizes, `adjustResize`).
 */
export function AuthScreenLayout({ art, children }: { art: ReactNode; children: ReactNode }) {
  return (
    <HeroBackground>
      <ScrollView
        contentContainerStyle={styles.grow}
        keyboardShouldPersistTaps="handled"
        bounces={false}
        overScrollMode="never"
      >
        <Hero>{art}</Hero>
        <Sheet>{children}</Sheet>
      </ScrollView>
    </HeroBackground>
  );
}

const styles = StyleSheet.create({
  fill: { flex: 1 },
  grow: { flexGrow: 1 },
  hero: { flex: 1 },
  center: { alignItems: 'center', justifyContent: 'center' },
});
