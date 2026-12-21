import { parseShare, type SlotShare } from './planChecks.ts';
import type { PlanSlot } from './plans.ts';

export interface SlotBounds {
  min: number;
  max: number;
  rest: boolean;
}

export function slotBounds(slots: readonly PlanSlot[], restShare: string): (SlotBounds | null)[] {
  const shares = slots.map((slot) => parseShare(slot.share, restShare));
  const restIndex = shares.findIndex((share) => share?.rest);
  const fixed = shares.filter((share): share is SlotShare => share !== null && !share.rest);
  const fixedMin = fixed.reduce((sum, share) => sum + share.min, 0);
  const fixedMax = fixed.reduce((sum, share) => sum + share.max, 0);
  return shares.map((share, slotIndex) => {
    if (share && !share.rest) {
      return { min: share.min, max: share.max, rest: false };
    }
    if (slotIndex === restIndex) {
      return { min: Math.max(0, 1 - fixedMax), max: Math.max(0, 1 - fixedMin), rest: true };
    }
    return null;
  });
}
