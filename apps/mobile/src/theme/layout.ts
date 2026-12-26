/** Spacing, radius, sizes and elevation (4.18). Spacing is a 4-point grid. */
export const spacing = {
  xs: 4,
  sm: 8,
  md: 12,
  lg: 16,
  xl: 24,
  xxl: 32,
  xxxl: 48,
} as const;

export const radius = {
  sm: 8,
  md: 12,
  lg: 16,
  /** Top corners of the white sheet of the onboarding and login screens (5.7, 5.9). */
  xl: 28,
  pill: 999,
} as const;

export const sizes = {
  /** Report §7: touch targets of at least 44x44 pt. */
  minTouchTarget: 44,
  buttonHeight: 52,
  inputHeight: 52,
  chipHeight: 44,
  borderWidth: 1,
  loader: 32,
  /** Width of the splash logo, in dp: the same value as the native splash (assets/bootsplash). */
  splashLogo: 100,
  avatar: { sm: 32, md: 48, lg: 72, xl: 112 },
  checkbox: 24,
  /** Google's "G" mark on the sign-in button (5.11): its drawable is 18 dp. */
  googleMark: 18,
  /** Page indicator of the onboarding: round dot, and the elongated pill of the current page. */
  dot: 8,
  dotActive: 24,
  /** Smallest height of the blue illustration area of the auth screens, so the form never hides it. */
  heroMin: 220,
  /** Flag column of the country picker. */
  flag: 32,
  /** Doctor cards (6.9, 6.12): width in the horizontal list, height of the photo area. */
  doctorCard: { width: 164, photo: 140 },
  /** Doctor profile (6.13): the large photo and the round icons of the four indicators. */
  doctorHeader: { photo: 260, statIcon: 48 },
  /** Shapes of the illustrations (5.7, 5.9): built from the theme, no image file. */
  art: {
    disc: 200,
    ringOuter: 176,
    ringInner: 132,
    core: 88,
    head: 24,
    shoulders: 44,
    card: 112,
    cardBand: 28,
    cell: 20,
    badge: 44,
    badgeBar: 4,
    tile: 104,
    cross: 52,
    crossBar: 16,
  },
} as const;

export const elevation = {
  none: 0,
  card: 2,
} as const;

export type AvatarSize = keyof typeof sizes.avatar;
