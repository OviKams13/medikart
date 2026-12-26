import type {
  DoctorProfileResponse,
  DoctorSummaryResponse,
  PageResponseDoctorSummaryResponse,
  SymptomResponse,
} from '@medikart/shared';
import { act } from 'react-test-renderer';
import type { FakeReply } from '../api/testUtils';
import type { RenderedScreen } from '../auth/testUtils';

/** Test data and helpers of the catalog screens. Not used by the app. */
export function doctor(
  id: string,
  over: Partial<DoctorSummaryResponse> = {},
): DoctorSummaryResponse {
  return {
    id,
    fullName: `Name ${id}`,
    specialty: { code: 'PEDIATRICS', label: 'Pédiatrie' },
    clinicName: 'Clinique Test',
    photoUrl: null,
    yearsExperience: 5,
    ratingAvg: null,
    reviewsCount: 0,
    fee: { amount: 20, currency: 'USD' },
    ...over,
  };
}

export function profile(
  id: string,
  over: Partial<DoctorProfileResponse> = {},
): DoctorProfileResponse {
  return {
    id,
    fullName: `Name ${id}`,
    specialty: { code: 'PEDIATRICS', label: 'Pédiatrie' },
    clinic: { id: 'c1', name: 'Clinique Test' },
    photoUrl: null,
    about: `About ${id}`,
    yearsExperience: 5,
    fee: { amount: 20, currency: 'USD' },
    timezone: 'Africa/Lubumbashi',
    slotDurationMin: 30,
    patientsCount: 0,
    ratingAvg: null,
    reviewsCount: 0,
    ...over,
  };
}

export function page(
  items: DoctorSummaryResponse[],
  over: Partial<PageResponseDoctorSummaryResponse> = {},
): PageResponseDoctorSummaryResponse {
  return { items, page: 0, size: 20, hasNext: false, ...over };
}

export const SYMPTOMS: SymptomResponse[] = [
  { code: 'FEVER', label: 'Fièvre', emoji: '😣', specialtyCodes: ['GENERAL_MEDICINE'] },
  { code: 'COUGH', label: 'Toux', emoji: '😷', specialtyCodes: ['PULMONOLOGY'] },
  { code: 'HEADACHE', label: 'Mal de tête', emoji: '🤕', specialtyCodes: ['NEUROLOGY'] },
  { code: 'NAUSEA', label: 'Nausées', emoji: '🤢', specialtyCodes: ['GASTROENTEROLOGY'] },
];

export const account = {
  data: { id: 'u1', displayName: 'Marie Kabila', profileCompleted: true },
} satisfies FakeReply;

export const pause = (ms: number) =>
  act(async () => new Promise<void>((resolve) => setTimeout(resolve, ms)));

/** Waits until no request is running, then one more tick for the screen to draw the answer. */
export async function settle(rendered: RenderedScreen) {
  for (let i = 0; i < 100; i++) {
    await pause(5);
    if (rendered.services.queryClient.isFetching() === 0) break;
  }
  await pause(5);
}
