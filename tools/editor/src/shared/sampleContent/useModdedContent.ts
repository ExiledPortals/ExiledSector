import { useQuery } from '@tanstack/react-query';
import { codeRevision } from '../../api/tooltipCode.ts';
import { ANSWER_QUERY_OPTIONS, isPendingAnswer } from './answerQuery.ts';
import { fetchModdedContent, type SampleContent } from './sampleContent.ts';

export function useModdedContent(content: SampleContent) {
  const query = useQuery({
    queryKey: ['moddedContent', codeRevision()],
    queryFn: fetchModdedContent,
    enabled: content === 'modded',
    ...ANSWER_QUERY_OPTIONS,
  });
  const answer = query.data;
  return {
    modded: answer && 'result' in answer ? answer.result : null,
    note: answer && 'note' in answer && !answer.pending ? answer.note : null,
    loading: content === 'modded' && (query.isFetching || isPendingAnswer(answer)),
  };
}
