import { parseShare, type SlotShare } from './planChecks.ts';
import type { PlanSlot } from './plans.ts';

export interface MakeupSegment {
  slotIndex: number;
  min: number;
  max: number;
  rest: boolean;
}

export interface FleetMakeup {
  segments: MakeupSegment[];
  scale: number;
  unfilled: number;
}

export function fleetMakeup(slots: readonly PlanSlot[], restShare: string): FleetMakeup {
  const shares = slots.map((slot) => parseShare(slot.share, restShare));
  const restIndex = shares.findIndex((share) => share?.rest);
  const fixed = shares
    .map((share, slotIndex) => ({ share, slotIndex }))
    .filter((entry): entry is { share: SlotShare; slotIndex: number } => entry.share !== null && !entry.share.rest);
  const fixedMin = fixed.reduce((sum, entry) => sum + entry.share.min, 0);
  const fixedMax = fixed.reduce((sum, entry) => sum + entry.share.max, 0);
  const segments: MakeupSegment[] = [];
  shares.forEach((share, slotIndex) => {
    if (share && !share.rest) {
      segments.push({ slotIndex, min: share.min, max: share.max, rest: false });
    } else if (slotIndex === restIndex) {
      segments.push({ slotIndex, min: Math.max(0, 1 - fixedMax), max: Math.max(0, 1 - fixedMin), rest: true });
    }
  });
  const total = segments.reduce((sum, segment) => sum + segment.max, 0);
  return { segments, scale: Math.max(1, total), unfilled: Math.max(0, 1 - total) };
}
