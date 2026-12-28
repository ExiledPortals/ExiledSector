import { useQuery } from '@tanstack/react-query';
import { fetchDataFiles } from '../../api/client.ts';
import { codeRevision } from '../../api/tooltipCode.ts';
import type { SampleContent } from '../npcPlans/model/sampleFleets.ts';
import { FACTION_TECH_RESOURCE, fetchFactionTech, parseOverridesCsv, type FactionTech, type TechOverrides } from './model/factionTech.ts';

const PENDING_RETRY_MS = 1500;

export interface FactionTechAnswer {
  factions: FactionTech[] | null;
  reach: number | null;
  note: string | null;
  loading: boolean;
}

export function useFactionTech(content: SampleContent): FactionTechAnswer {
  const query = useQuery({
    queryKey: ['factionTech', content, codeRevision()],
    queryFn: () => fetchFactionTech(content),
    staleTime: Infinity,
    refetchInterval: (current) => (current.state.data && 'pending' in current.state.data && current.state.data.pending ? PENDING_RETRY_MS : false),
  });
  const answer = query.data;
  const result = answer && 'result' in answer ? answer.result : null;
  return {
    factions: result ? result.factions : null,
    reach: result ? result.reach : null,
    note: answer && 'note' in answer ? answer.note : null,
    loading: query.isFetching || (answer !== undefined && 'pending' in answer && answer.pending),
  };
}

export function useTechOverrides(): TechOverrides | null {
  const query = useQuery({
    queryKey: ['techOverrides'],
    queryFn: async () => parseOverridesCsv((await fetchDataFiles([FACTION_TECH_RESOURCE]))[FACTION_TECH_RESOURCE].content),
  });
  return query.data ?? null;
}
