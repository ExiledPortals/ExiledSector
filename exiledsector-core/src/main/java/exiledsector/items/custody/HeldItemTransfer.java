package exiledsector.items.custody;

import exiledsector.items.Item;

public final class HeldItemTransfer {

    public interface Slots {

        String targetRefusal(Item item);

        Item targetOccupant();

        boolean holderAccepts(Item occupant);

        boolean unequipFromHolder();

        boolean equipOnTarget(Item item);

        boolean equipOnHolder(Item item);
    }

    public enum Result {
        MOVED, SWAPPED, OCCUPANT_STORED, UNREACHABLE, TARGET_REFUSED, SLOT_FULL, FAILED;

        public boolean moved() {
            return this == MOVED || this == SWAPPED || this == OCCUPANT_STORED;
        }
    }

    public record Destination(String shipId, String dockedMarketId) {
    }

    public record Outcome(Result result, Item occupant, String refusal) {

        public static Outcome of(Result result) {
            return new Outcome(result, null, null);
        }
    }

    private HeldItemTransfer() {
    }

    public static boolean offered(HeldItem heldItem, Destination destination) {
        return heldItem != null && destination != null && heldItem.transferableWhileDockedAt(destination.dockedMarketId())
                && !heldItem.shipId().equals(destination.shipId());
    }

    public static Outcome move(HeldItem heldItem, Item item, Destination destination, Slots slots) {
        if (!offered(heldItem, destination)) {
            return Outcome.of(Result.UNREACHABLE);
        }
        String targetRefusal = slots.targetRefusal(item);
        if (targetRefusal != null) {
            return new Outcome(Result.TARGET_REFUSED, null, targetRefusal);
        }
        Item occupant = slots.targetOccupant();
        if (occupant != null && !slots.holderAccepts(occupant)) {
            return new Outcome(Result.SLOT_FULL, occupant, null);
        }
        if (!slots.unequipFromHolder()) {
            return Outcome.of(Result.FAILED);
        }
        if (!slots.equipOnTarget(item)) {
            slots.equipOnHolder(item);
            return Outcome.of(Result.FAILED);
        }
        if (occupant == null) {
            return Outcome.of(Result.MOVED);
        }
        return new Outcome(slots.equipOnHolder(occupant) ? Result.SWAPPED : Result.OCCUPANT_STORED, occupant, null);
    }
}
