import { StyleSheet, View } from 'react-native';
import { useTheme } from '../theme';

export type AuthArtKind = 'book' | 'call' | 'login';

/**
 * Simple illustrations for the blue area of the auth screens (5.7, 5.9), drawn with plain views
 * and theme values: no image file, nothing copied from the mockups. Decorative: hidden from
 * screen readers (the texts below carry the meaning).
 */
export function AuthArt({ kind }: { kind: AuthArtKind }) {
  const theme = useTheme();
  const { art } = theme.sizes;
  return (
    <View
      testID={`art-${kind}`}
      accessibilityElementsHidden
      importantForAccessibility="no-hide-descendants"
      style={[
        styles.center,
        {
          width: art.disc,
          height: art.disc,
          borderRadius: art.disc / 2,
          backgroundColor: theme.colors.primarySoft,
        },
      ]}
    >
      {kind === 'book' && <BookArt />}
      {kind === 'call' && <CallArt />}
      {kind === 'login' && <LoginArt />}
    </View>
  );
}

/** A calendar card with one chosen day, and a "done" badge: book a doctor. */
function BookArt() {
  const theme = useTheme();
  const { art } = theme.sizes;
  const cells = [0, 1, 2, 3, 4, 5];
  return (
    <View>
      <View
        // `clip` keeps the blue band inside the rounded corners.
        style={[
          styles.clip,
          {
            width: art.card,
            borderRadius: theme.radius.lg,
            backgroundColor: theme.colors.surface,
            elevation: theme.elevation.card,
          },
        ]}
      >
        <View style={{ height: art.cardBand, backgroundColor: theme.colors.primary }} />
        <View style={[styles.grid, { padding: theme.spacing.md, gap: theme.spacing.sm }]}>
          {cells.map((cell) => (
            <View
              key={cell}
              style={{
                width: art.cell,
                height: art.cell,
                borderRadius: theme.radius.sm / 2,
                backgroundColor: cell === 4 ? theme.colors.primary : theme.colors.surfaceMuted,
              }}
            />
          ))}
        </View>
      </View>
      <View
        style={[
          styles.center,
          styles.badge,
          {
            width: art.badge,
            height: art.badge,
            borderRadius: art.badge / 2,
            backgroundColor: theme.colors.success,
            borderWidth: theme.spacing.xs,
            borderColor: theme.colors.primarySoft,
            right: -art.badge / 3,
            bottom: -art.badge / 3,
          },
        ]}
      >
        <Cross size={art.badge / 2} bar={art.badgeBar} color={theme.colors.onPrimary} />
      </View>
    </View>
  );
}

/** A person in the middle of sound rings: consult by voice call. */
function CallArt() {
  const theme = useTheme();
  const { art } = theme.sizes;
  const ring = (size: number) => ({
    position: 'absolute' as const,
    width: size,
    height: size,
    borderRadius: size / 2,
    borderWidth: theme.sizes.borderWidth * 2,
    borderColor: theme.colors.primary,
    opacity: 0.25,
  });
  return (
    <View style={styles.center}>
      <View style={ring(art.ringOuter)} />
      <View style={ring(art.ringInner)} />
      <View
        style={[
          styles.center,
          styles.clip,
          {
            width: art.core,
            height: art.core,
            borderRadius: art.core / 2,
            backgroundColor: theme.colors.primary,
          },
        ]}
      >
        <View
          style={{
            width: art.head,
            height: art.head,
            borderRadius: art.head / 2,
            backgroundColor: theme.colors.onPrimary,
            marginBottom: theme.spacing.xs,
          }}
        />
        <View
          style={{
            width: art.shoulders,
            height: art.shoulders / 2,
            borderTopLeftRadius: art.shoulders / 2,
            borderTopRightRadius: art.shoulders / 2,
            backgroundColor: theme.colors.onPrimary,
          }}
        />
      </View>
    </View>
  );
}

/** A white tile with a health cross: the login screen. */
function LoginArt() {
  const theme = useTheme();
  const { art } = theme.sizes;
  return (
    <View
      style={[
        styles.center,
        {
          width: art.tile,
          height: art.tile,
          borderRadius: theme.radius.lg,
          backgroundColor: theme.colors.surface,
          elevation: theme.elevation.card,
        },
      ]}
    >
      <Cross size={art.cross} bar={art.crossBar} color={theme.colors.primary} />
    </View>
  );
}

function Cross({ size, bar, color }: { size: number; bar: number; color: string }) {
  return (
    <View style={{ width: size, height: size }}>
      <View
        style={[
          styles.bar,
          { left: (size - bar) / 2, width: bar, height: size, backgroundColor: color },
        ]}
      />
      <View
        style={[
          styles.bar,
          { top: (size - bar) / 2, width: size, height: bar, backgroundColor: color },
        ]}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  center: { alignItems: 'center', justifyContent: 'center' },
  clip: { overflow: 'hidden' },
  grid: { flexDirection: 'row', flexWrap: 'wrap', justifyContent: 'center' },
  badge: { position: 'absolute' },
  bar: { position: 'absolute' },
});
