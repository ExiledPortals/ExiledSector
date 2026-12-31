const PENDING_RETRY_MS = 1500;

interface AnswerQuery {
  state: { data?: object };
}

export function isPendingAnswer(answer: object | undefined): boolean {
  return answer !== undefined && 'pending' in answer && answer.pending === true;
}

export function isFailedAnswer(answer: object | undefined): boolean {
  return answer !== undefined && 'pending' in answer && answer.pending === false;
}

export const ANSWER_QUERY_OPTIONS = {
  refetchInterval: (query: AnswerQuery) => (isPendingAnswer(query.state.data) ? PENDING_RETRY_MS : (false as const)),
  staleTime: (query: AnswerQuery) => (isFailedAnswer(query.state.data) ? 0 : Infinity),
};
