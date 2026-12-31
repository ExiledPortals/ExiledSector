import { describe, expect, it } from 'vitest';
import { ANSWER_QUERY_OPTIONS } from './answerQuery.ts';

const { refetchInterval, staleTime } = ANSWER_QUERY_OPTIONS;

describe('answer queries', () => {
  it('asks again while the answer is pending', () => {
    expect(refetchInterval({ state: { data: { note: 'Building...', pending: true } } })).toBeGreaterThan(0);
    expect(refetchInterval({ state: { data: { note: 'Failed', pending: false } } })).toBe(false);
    expect(refetchInterval({ state: { data: { result: {} } } })).toBe(false);
    expect(refetchInterval({ state: {} })).toBe(false);
  });

  it('keeps a result for good and a failure for no longer than it is on screen', () => {
    expect(staleTime({ state: { data: { result: {} } } })).toBe(Infinity);
    expect(staleTime({ state: { data: { note: 'Failed', pending: false } } })).toBe(0);
  });
});
