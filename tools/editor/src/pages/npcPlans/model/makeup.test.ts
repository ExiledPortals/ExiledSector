import { describe, expect, it } from 'vitest';
import { repositoryVocabulary } from '../../../test/testVocabulary.ts';
import { slotTargets } from './makeup.ts';
import { blankSlot } from './testSlots.ts';

const { npcPlans } = repositoryVocabulary();

function shares(...shareTexts: string[]) {
  return shareTexts.map((share, slotIndex) => blankSlot({ slot: `slot_${slotIndex}`, share }));
}

describe('slot targets', () => {
  it('gives the rest slot what the other targets leave, optional ones included', () => {
    expect(slotTargets(shares('0.4', '0.23', '0.1 optional', 'rest'), npcPlans)).toEqual([
      { target: 0.4, optional: false, rest: false },
      { target: 0.23, optional: false, rest: false },
      { target: 0.1, optional: true, rest: false },
      { target: expect.closeTo(0.27), optional: false, rest: true },
    ]);
  });

  it('skips bad shares and later rest slots', () => {
    const targets = slotTargets(shares('0.2-0.4', 'lots', '0.1', 'rest', 'rest'), npcPlans);

    expect(targets.map((target) => target !== null)).toEqual([false, false, true, true, false]);
    expect(targets[3]).toEqual({ target: expect.closeTo(0.9), optional: false, rest: true });
  });
});
