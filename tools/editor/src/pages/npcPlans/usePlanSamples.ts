import { useQuery } from '@tanstack/react-query';
import { useCallback, useRef, useState } from 'react';
import { codeRevision } from '../../api/tooltipCode.ts';
import { fetchSampleFleet, fetchSlotHulls, type GeneratedFleet, type SampleSettings, type SlotHullsResult } from './model/sampleFleets.ts';

const PENDING_RETRY_MS = 1500;

export interface GeneratedFleets {
  fleets: GeneratedFleet[];
  loading: boolean;
  note: string | null;
  generate: (settings: SampleSettings) => void;
  generateMore: (settings: SampleSettings) => void;
}

export function useGeneratedFleets(planId: string): GeneratedFleets {
  const [fleets, setFleets] = useState<GeneratedFleet[]>([]);
  const [loading, setLoading] = useState(false);
  const [note, setNote] = useState<string | null>(null);
  const latestRequest = useRef(0);
  const run = useCallback(
    (settings: SampleSettings, append: boolean) => {
      latestRequest.current += 1;
      const requestNumber = latestRequest.current;
      setLoading(true);
      setNote(null);
      void fetchSampleFleet(planId, settings).then((answer) => {
        if (requestNumber !== latestRequest.current) {
          return;
        }
        setLoading(false);
        if ('result' in answer) {
          const generated = { seed: settings.seed, result: answer.result };
          setFleets((current) => (append ? [...current, generated] : [generated]));
        } else {
          setNote(answer.note);
        }
      });
    },
    [planId],
  );
  const generate = useCallback((settings: SampleSettings) => run(settings, false), [run]);
  const generateMore = useCallback((settings: SampleSettings) => run(settings, true), [run]);
  return { fleets, loading, note, generate, generateMore };
}

export type SlotHullsState = { status: 'loading' } | { status: 'note'; note: string } | { status: 'done'; result: SlotHullsResult };

export function useSlotHulls(planId: string, settings: SampleSettings): SlotHullsState {
  const query = useQuery({
    queryKey: ['slotHulls', codeRevision(), planId, settings.content, settings.faction, settings.gates],
    queryFn: () => fetchSlotHulls(planId, settings),
    enabled: settings.faction !== '',
    staleTime: Infinity,
    refetchInterval: (current) => (current.state.data && 'pending' in current.state.data && current.state.data.pending ? PENDING_RETRY_MS : false),
  });
  const answer = query.data;
  if (!answer || ('pending' in answer && answer.pending)) {
    return { status: 'loading' };
  }
  return 'result' in answer ? { status: 'done', result: answer.result } : { status: 'note', note: answer.note };
}
