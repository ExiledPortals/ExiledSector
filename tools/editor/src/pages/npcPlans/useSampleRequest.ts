import { useCallback, useRef, useState } from 'react';
import type { SampleAnswer } from './model/sampleFleets.ts';

export type SampleState<TResult> = { status: 'idle' } | { status: 'loading' } | { status: 'done'; result: TResult } | { status: 'note'; note: string };

export function useSampleRequest<TResult>(): [SampleState<TResult>, (request: () => Promise<SampleAnswer<TResult>>) => void] {
  const [state, setState] = useState<SampleState<TResult>>({ status: 'idle' });
  const latestRequest = useRef(0);
  const run = useCallback((request: () => Promise<SampleAnswer<TResult>>) => {
    latestRequest.current += 1;
    const requestNumber = latestRequest.current;
    setState({ status: 'loading' });
    void request().then((answer) => {
      if (requestNumber === latestRequest.current) {
        setState('result' in answer ? { status: 'done', result: answer.result } : { status: 'note', note: answer.note });
      }
    });
  }, []);
  return [state, run];
}
