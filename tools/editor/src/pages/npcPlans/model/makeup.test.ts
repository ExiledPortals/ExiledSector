import { describe, expect, it } from 'vitest';
import { slotBounds } from './makeup.ts';
import { blankSlot } from './testSlots.ts';

function shares(...shareTexts: string[]) {
  return shareTexts.map((share, slotIndex) => blankSlot({ slot: `slot_${slotIndex}`, share }));
}

describe('slot bounds', () => {
  it('gives the rest slot what the other slots leave at their largest and smallest shares', () => {
    expect(slotBounds(shares('0.3-0.5', '0.15-0.3', '0.2-0.35', 'rest'), 'rest')).toEqual([
      { min: 0.3, max: 0.5, rest: false },
      { min: 0.15, max: 0.3, rest: false },
      { min: 0.2, max: 0.35, rest: false },
      { min: 0, max: expect.closeTo(0.35), rest: true },
    ]);
  });

  it('skips bad shares and later rest slots', () => {
    const bounds = slotBounds(shares('0.2-0.4', 'lots', '0.1', 'rest', 'rest'), 'rest');

    expect(bounds.map((bound) => bound !== null)).toEqual([true, false, true, true, false]);
    expect(bounds[3]).toEqual({ min: expect.closeTo(0.5), max: expect.closeTo(0.7), rest: true });
  });
});
