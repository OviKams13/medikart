import { PlaceholderScreen } from '../components';
import { useTranslation } from '../i18n';

// Placeholder of the navigation tree (4.21), replaced by the doctor profile at 6.13.

export function DoctorProfileScreen() {
  const { t } = useTranslation();
  return <PlaceholderScreen title={t('screens.doctorProfile')} />;
}
