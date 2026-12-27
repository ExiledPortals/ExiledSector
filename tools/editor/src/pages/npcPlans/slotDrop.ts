import type { DragEvent } from 'react';
import { placeSlot, type PlacementEdit } from './model/placements.ts';

export const SLOT_DRAG_TYPE = 'application/x-exiledsector-slot';

export function slotDropHandlers(planId: string, onEdit: PlacementEdit, setDropping: (dropping: boolean) => void) {
  return {
    onDragOver: (event: DragEvent<HTMLDivElement>) => {
      if (event.dataTransfer.types.includes(SLOT_DRAG_TYPE)) {
        event.preventDefault();
        setDropping(true);
      }
    },
    onDragLeave: () => setDropping(false),
    onDrop: (event: DragEvent<HTMLDivElement>) => {
      setDropping(false);
      const slotId = event.dataTransfer.getData(SLOT_DRAG_TYPE);
      if (slotId !== '') {
        event.preventDefault();
        onEdit((draft) => placeSlot(draft, planId, slotId));
      }
    },
  };
}
