import { describe, expect, it } from 'vitest';
import { fleetMakeup } from './makeup.ts';
import { newSlot, type PlanSlot } from './plans.ts';

function shares(...shareTexts: string[]): PlanSlot[] {
  return shareTexts.map((share, slotIndex) => ({ ...newSlot(`slot_${slotIndex}`), share }));
}

describe('fleet makeup', () => {
  it('gives the rest slot what the other slots leave at their largest and smallest shares', () => {
    const makeup = fleetMakeup(shares('0.3-0.5', '0.15-0.3', '0.2-0.35', 'rest'), 'rest');

    expect(makeup.segments.map((segment) => [segment.slotIndex, segment.min, segment.max, segment.rest])).toEqual([
      [0, 0.3, 0.5, false],
      [1, 0.15, 0.3, false],
      [2, 0.2, 0.35, false],
      [3, 0, expect.closeTo(0.35), true],
    ]);
    expect(makeup.scale).toBeCloseTo(1.5);
    expect(makeup.unfilled).toBe(0);
  });

  it('leaves the part no slot can fill empty and skips bad shares and later rest slots', () => {
    const makeup = fleetMakeup(shares('0.2-0.4', 'lots', '0.1', 'rest', 'rest'), 'rest');

    expect(makeup.segments.map((segment) => segment.slotIndex)).toEqual([0, 2, 3]);
    expect(makeup.segments[2]).toEqual({ slotIndex: 3, min: expect.closeTo(0.5), max: expect.closeTo(0.7), rest: true });
    expect(makeup.scale).toBeCloseTo(1.2);
    expect(fleetMakeup(shares('0.2-0.4', '0.1'), 'rest').unfilled).toBeCloseTo(0.5);
  });
});
