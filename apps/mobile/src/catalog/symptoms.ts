import type { SymptomResponse } from '@medikart/shared';
import { useQuery } from '@tanstack/react-query';
import { useApiClient } from '../api';
import { useLocale } from '../i18n';

/** The symptoms of the chips, from the server (D1.1-09). They rarely change: kept for an hour. */
export function useSymptoms() {
  const client = useApiClient();
  const locale = useLocale();
  return useQuery({
    queryKey: ['symptoms', locale],
    staleTime: 60 * 60 * 1000,
    queryFn: async ({ signal }) => {
      const data = await client.get<SymptomResponse[]>('/symptoms', { signal });
      return Array.isArray(data) ? data : [];
    },
  });
}
