import { useQuery } from '@tanstack/react-query';
import { codeRevision } from '../../api/tooltipCode.ts';
import { fetchModListContent, type SampleContent } from './model/sampleFleets.ts';

const PENDING_RETRY_MS = 1500;

export function useModListContent(content: SampleContent) {
  const query = useQuery({
    queryKey: ['modListContent', codeRevision()],
    queryFn: fetchModListContent,
    enabled: content === 'modlist',
    staleTime: Infinity,
    refetchInterval: (current) => (current.state.data && 'pending' in current.state.data && current.state.data.pending ? PENDING_RETRY_MS : false),
  });
  const answer = query.data;
  return {
    modList: answer && 'result' in answer ? answer.result : null,
    note: answer && 'note' in answer && !answer.pending ? answer.note : null,
    loading: content === 'modlist' && (query.isFetching || (answer !== undefined && 'pending' in answer && answer.pending)),
  };
}
