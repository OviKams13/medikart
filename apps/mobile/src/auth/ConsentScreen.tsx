import { toApiInstant } from '@medikart/shared';
import { useState } from 'react';
import { Linking, Pressable, ScrollView, StyleSheet, View } from 'react-native';
import { useAppConfig, useNow } from '../api';
import { consentAccepted, useAppDispatch } from '../app/store';
import { AppText, Button, Checkbox, ScreenContainer } from '../components';
import { useTranslation } from '../i18n';
import { useTheme } from '../theme';
import { CONSENT_VERSION, resolvePrivacyPolicyUrl } from './consent';

const POINTS = ['consent.point1', 'consent.point2', 'consent.point3', 'consent.point4'] as const;

/**
 * Consent and privacy policy, shown once before the first login (report EF-29, plan 5.8).
 * The patient ticks the box (never ticked by default), then continues; the answer is saved on the
 * device with the version of the text and the time, and the auth navigator moves on by itself.
 *
 * The policy link comes from `/app-config`. While the server has none (until the domain exists,
 * 15.8) the screen says so instead of showing a dead link.
 */
export function ConsentScreen() {
  const theme = useTheme();
  const { t } = useTranslation();
  const dispatch = useAppDispatch();
  const now = useNow();
  const config = useAppConfig();
  const [accepted, setAccepted] = useState(false);
  const [linkFailed, setLinkFailed] = useState(false);

  const policyUrl = resolvePrivacyPolicyUrl(config.data?.legalLinks?.privacyPolicyUrl);
  // While the config is still loading the answer is unknown: show neither the link nor the notice.
  const policyKnown = config.isSuccess || config.isError;

  const openPolicy = async (url: string) => {
    setLinkFailed(false);
    try {
      await Linking.openURL(url);
    } catch {
      setLinkFailed(true);
    }
  };

  const accept = () =>
    dispatch(consentAccepted({ version: CONSENT_VERSION, acceptedAt: toApiInstant(now()) }));

  return (
    <ScreenContainer>
      <ScrollView
        style={styles.fill}
        contentContainerStyle={{ gap: theme.spacing.lg, paddingBottom: theme.spacing.lg }}
      >
        <AppText variant="display" accessibilityRole="header">
          {t('consent.title')}
        </AppText>
        <AppText color="textSecondary">{t('consent.intro')}</AppText>
        <View style={{ gap: theme.spacing.md }}>
          {POINTS.map((key) => (
            <View key={key} style={[styles.point, { gap: theme.spacing.md }]}>
              <View
                importantForAccessibility="no"
                style={{
                  width: theme.sizes.dot,
                  height: theme.sizes.dot,
                  borderRadius: theme.radius.pill,
                  marginTop: theme.spacing.sm,
                  backgroundColor: theme.colors.primary,
                }}
              />
              <AppText style={styles.fill}>{t(key)}</AppText>
            </View>
          ))}
        </View>

        {policyUrl ? (
          <Pressable
            testID="consent-policy-link"
            onPress={() => openPolicy(policyUrl)}
            accessibilityRole="link"
            accessibilityLabel={t('consent.policyLink')}
            style={[styles.link, { minHeight: theme.sizes.minTouchTarget }]}
          >
            <AppText variant="bodyStrong" color="primary" style={styles.underline}>
              {t('consent.policyLink')}
            </AppText>
          </Pressable>
        ) : policyKnown ? (
          <AppText testID="consent-policy-missing" variant="label" color="textSecondary">
            {t('consent.policyUnavailable')}
          </AppText>
        ) : null}
        {linkFailed ? (
          <AppText variant="caption" color="danger" accessibilityRole="alert">
            {t('consent.linkError')}
          </AppText>
        ) : null}
      </ScrollView>

      <View style={{ gap: theme.spacing.md, paddingTop: theme.spacing.md }}>
        <Checkbox
          testID="consent-checkbox"
          label={t('consent.checkbox')}
          checked={accepted}
          onChange={setAccepted}
        />
        <Button
          testID="consent-continue"
          title={t('consent.continue')}
          onPress={accept}
          disabled={!accepted}
        />
      </View>
    </ScreenContainer>
  );
}

const styles = StyleSheet.create({
  fill: { flex: 1 },
  point: { flexDirection: 'row' },
  link: { justifyContent: 'center' },
  underline: { textDecorationLine: 'underline' },
});
