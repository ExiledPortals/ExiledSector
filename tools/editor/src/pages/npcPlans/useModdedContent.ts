import { useQuery } from '@tanstack/react-query';
import { codeRevision } from '../../api/tooltipCode.ts';
import { fetchModdedContent, type SampleContent } from './model/sampleFleets.ts';

const PENDING_RETRY_MS = 1500;

export function useModdedContent(content: SampleContent) {
  const query = useQuery({
    queryKey: ['moddedContent', codeRevision()],
    queryFn: fetchModdedContent,
    enabled: content === 'modded',
    staleTime: Infinity,
    refetchInterval: (current) => (current.state.data && 'pending' in current.state.data && current.state.data.pending ? PENDING_RETRY_MS : false),
  });
  const answer = query.data;
  return {
    modded: answer && 'result' in answer ? answer.result : null,
    note: answer && 'note' in answer && !answer.pending ? answer.note : null,
    loading: content === 'modded' && (query.isFetching || (answer !== undefined && 'pending' in answer && answer.pending)),
  };
}
