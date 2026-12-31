import { useQuery } from '@tanstack/react-query';
import { codeRevision } from '../../api/tooltipCode.ts';
import { ANSWER_QUERY_OPTIONS, isFailedAnswer, isPendingAnswer } from '../../shared/sampleContent/answerQuery.ts';
import type { SampleContent } from '../../shared/sampleContent/sampleContent.ts';
import { fetchFactionTech, type FactionTech } from './model/factionTech.ts';

export interface FactionTechAnswer {
  factions: FactionTech[] | null;
  reach: number | null;
  note: string | null;
  loading: boolean;
  failed: boolean;
  retry: () => void;
}

export function useFactionTech(content: SampleContent): FactionTechAnswer {
  const query = useQuery({
    queryKey: ['factionTech', content, codeRevision()],
    queryFn: () => fetchFactionTech(content),
    ...ANSWER_QUERY_OPTIONS,
  });
  const answer = query.data;
  const result = answer && 'result' in answer ? answer.result : null;
  return {
    factions: result ? result.factions : null,
    reach: result ? result.reach : null,
    note: answer && 'note' in answer ? answer.note : null,
    loading: query.isFetching || isPendingAnswer(answer),
    failed: !query.isFetching && isFailedAnswer(answer),
    retry: () => void query.refetch(),
  };
}
