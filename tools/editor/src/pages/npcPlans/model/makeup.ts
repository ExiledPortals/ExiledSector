import { parseShare, type ShareWords, type SlotShare } from './planChecks.ts';
import type { PlanSlot } from './plans.ts';

export function slotTargets(slots: readonly PlanSlot[], words: ShareWords): (SlotShare | null)[] {
  const shares = slots.map((slot) => parseShare(slot.share, words));
  const restIndex = shares.findIndex((share) => share?.rest);
  const fixedTargets = shares.reduce((sum, share) => sum + (share && !share.rest ? share.target : 0), 0);
  return shares.map((share, slotIndex) => {
    if (share && !share.rest) {
      return share;
    }
    if (slotIndex === restIndex) {
      return { target: Math.max(0, 1 - fixedTargets), optional: false, rest: true };
    }
    return null;
  });
}
