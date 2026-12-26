import type {
  DoctorProfileResponse,
  DoctorSummaryResponse,
  PageResponseDoctorSummaryResponse,
} from '@medikart/shared';
import { useInfiniteQuery, useQuery } from '@tanstack/react-query';
import { fetchMyAccount } from '../auth';
import { useApiClient, type ApiClient, type RequestOptions } from '../api';
import { useLocale } from '../i18n';

/**
 * The server data of the catalog. Every key carries the language: specialty and symptom labels are
 * translated by the server (`Accept-Language`), so another language is another answer.
 */

/** Cards shown on the home screen before "See all". */
export const TOP_DOCTORS_SIZE = 10;
/** Page size of the full list and of the search (report §6: 20 by default). */
export const PAGE_SIZE = 20;

export type DoctorPage = PageResponseDoctorSummaryResponse;

/** A list the server did not send (an unexpected body) is shown as empty, not as a crash. */
export function asPage(data: DoctorPage | undefined): DoctorPage {
  const items = Array.isArray(data?.items) ? data.items : [];
  return {
    items,
    page: data?.page ?? 0,
    size: data?.size ?? PAGE_SIZE,
    hasNext: data?.hasNext === true && items.length > 0,
  };
}

export async function fetchDoctorPage(
  client: ApiClient,
  path: '/doctors' | '/doctors/search',
  options: RequestOptions,
) {
  return asPage(await client.get<DoctorPage>(path, options));
}

/** The pages seen so far as one list; a doctor who moved between two pages appears once. */
export function uniqueDoctors(pages: DoctorPage[] | undefined): DoctorSummaryResponse[] {
  const byId = new Map<string, DoctorSummaryResponse>();
  for (const page of pages ?? []) {
    for (const doctor of page.items) {
      byId.set(doctor.id, doctor);
    }
  }
  return [...byId.values()];
}

/** Server pagination as React Query pages: the next page exists while `hasNext` says so. */
export function useDoctorPages(
  queryKey: readonly unknown[],
  path: '/doctors' | '/doctors/search',
  params: Record<string, string | undefined>,
  enabled = true,
) {
  const client = useApiClient();
  return useInfiniteQuery({
    queryKey,
    enabled,
    initialPageParam: 0,
    queryFn: ({ pageParam, signal }) =>
      fetchDoctorPage(client, path, {
        params: { ...params, page: pageParam, size: PAGE_SIZE },
        signal,
      }),
    getNextPageParam: (last) => (last.hasNext ? last.page + 1 : undefined),
  });
}

/** The first doctors in "Top" order (D1.2-05), filtered by the selected symptom. */
export function useTopDoctors(symptomCode: string | null) {
  const client = useApiClient();
  const locale = useLocale();
  return useQuery({
    queryKey: ['doctors', 'top', locale, symptomCode],
    queryFn: ({ signal }) =>
      fetchDoctorPage(client, '/doctors', {
        params: { symptom: symptomCode ?? undefined, size: TOP_DOCTORS_SIZE },
        signal,
      }),
  });
}

/** One doctor's profile (EF-12). The server answers 404 for a doctor who is no longer listed. */
export function useDoctorProfile(doctorId: string) {
  const client = useApiClient();
  const locale = useLocale();
  return useQuery({
    queryKey: ['doctors', 'profile', locale, doctorId],
    queryFn: async ({ signal }) => {
      const data = await client.get<DoctorProfileResponse>(
        `/doctors/${encodeURIComponent(doctorId)}`,
        { signal },
      );
      // An unexpected body is an error with a retry, not a crash.
      if (!data?.specialty || !data.fee) throw new Error('Unexpected doctor profile');
      return data;
    },
  });
}

/**
 * The signed-in person, for the greeting. `null` when the server has no account for them.
 * Personal data: dropped from the cache as soon as no screen shows it (`gcTime: 0`), so that
 * after any kind of sign-out the next person never sees the previous name.
 */
export function useMyAccount() {
  const client = useApiClient();
  return useQuery({ queryKey: ['me'], queryFn: () => fetchMyAccount(client), gcTime: 0 });
}
