package exiledsector.ui;

import exiledsector.items.Item;
import exiledsector.items.custody.HeldItem;
import exiledsector.items.custody.HeldItemTransfer;
import exiledsector.items.hull.ShipSection;

final class SectionTransfer {

    private SectionTransfer() {
    }

    static HeldItemTransfer.Outcome intoSection(SectionEditor target, ShipSection section, Item item, HeldItem heldItem, String dockedMarketId) {
        ShipSection heldSection = heldItem == null || !heldItem.installation().isSection() ? null : ShipSection.byIdOrNull(heldItem.installation().sectionType());
        if (target == null || section == null || item == null || heldSection == null || heldItem.member() == null) {
            return HeldItemTransfer.Outcome.of(HeldItemTransfer.Result.FAILED);
        }
        SectionEditor holder = new SectionEditor(heldItem.member(), heldItem.member().getVariant(), null);
        return HeldItemTransfer.move(heldItem, item, new HeldItemTransfer.Destination(target.shipId(), dockedMarketId), new HeldItemTransfer.Slots() {
            @Override
            public String targetRefusal(Item incoming) {
                String refusal = target.transferRefusal(section, incoming);
                if (refusal != null) {
                    return refusal;
                }
                String reservationRefusal = target.installReservationRefusal(section, incoming);
                if (reservationRefusal == null) {
                    reservationRefusal = holder.swapOutReservationRefusal(heldSection, target.occupant(section));
                    target.rememberRefusal(reservationRefusal);
                }
                return reservationRefusal;
            }

            @Override
            public Item targetOccupant() {
                return target.occupant(section);
            }

            @Override
            public boolean holderAccepts(Item occupant) {
                return holder.accepts(heldSection, occupant);
            }

            @Override
            public boolean unequipFromHolder() {
                Item held = holder.occupant(heldSection);
                return held != null && held.id().equals(item.id()) && holder.removeFromSection(heldSection);
            }

            @Override
            public boolean equipOnTarget(Item incoming) {
                return target.installInSection(section, incoming);
            }

            @Override
            public boolean equipOnHolder(Item returning) {
                return holder.restoreInSection(heldSection, returning);
            }
        });
    }
}
