package exiledsector.items.custody;

import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.items.Item;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class HeldItemTransferTest {

    private static final String HOLDER_ID = "holder";
    private static final String TARGET_ID = "target";
    private static final String MARKET_ID = "jangala";
    private static final HeldItemTransfer.Destination DOCKED_THERE = new HeldItemTransfer.Destination(TARGET_ID, MARKET_ID);

    private final Item item = mock(Item.class);
    private final Item occupant = mock(Item.class);

    private static HeldItem heldIn(ShipPlace.Kind kind) {
        FleetMemberAPI holder = mock(FleetMemberAPI.class);
        ShipPlace place = kind == ShipPlace.Kind.STORAGE ? ShipPlace.stored(holder, "Storage", "Jangala", MARKET_ID) : ShipPlace.of(holder, kind);
        return new HeldItem(new SocketCustody.Installation(HOLDER_ID, "socket"), place);
    }

    private static HeldItem stored() {
        return heldIn(ShipPlace.Kind.STORAGE);
    }

    @Test
    void onlyItemsOnAStoredShipOtherThanTheTargetAreOffered() {
        assertTrue(HeldItemTransfer.offered(stored(), DOCKED_THERE));
        assertFalse(HeldItemTransfer.offered(stored(), new HeldItemTransfer.Destination(HOLDER_ID, MARKET_ID)));
        assertFalse(HeldItemTransfer.offered(null, DOCKED_THERE));
        assertFalse(HeldItemTransfer.offered(new HeldItem(new SocketCustody.Installation(HOLDER_ID, "socket"), null), DOCKED_THERE));
        for (ShipPlace.Kind kind : List.of(ShipPlace.Kind.PLAYER_FLEET, ShipPlace.Kind.OTHER_FLEET, ShipPlace.Kind.INDUSTRIAL_EVOLUTION, ShipPlace.Kind.DOCKED)) {
            assertFalse(HeldItemTransfer.offered(heldIn(kind), DOCKED_THERE), kind.name());
        }
    }

    @Test
    void anUnreachableHolderIsLeftUntouched() {
        FakeSlots slots = new FakeSlots();

        for (ShipPlace.Kind kind : List.of(ShipPlace.Kind.OTHER_FLEET, ShipPlace.Kind.INDUSTRIAL_EVOLUTION, ShipPlace.Kind.DOCKED)) {
            assertEquals(HeldItemTransfer.Result.UNREACHABLE, HeldItemTransfer.move(heldIn(kind), item, DOCKED_THERE, slots).result());
        }
        HeldItem lost = new HeldItem(new SocketCustody.Installation(HOLDER_ID, "socket"), null);
        assertEquals(HeldItemTransfer.Result.UNREACHABLE, HeldItemTransfer.move(lost, item, DOCKED_THERE, slots).result());
        assertEquals(List.of(), slots.calls);
    }

    @Test
    void aStoredHolderIsOnlyReachableWhileDockedAtItsMarket() {
        FakeSlots slots = new FakeSlots();
        HeldItemTransfer.Destination elsewhere = new HeldItemTransfer.Destination(TARGET_ID, "chicomoztoc");
        HeldItemTransfer.Destination inSpace = new HeldItemTransfer.Destination(TARGET_ID, null);

        assertFalse(HeldItemTransfer.offered(stored(), elsewhere));
        assertFalse(HeldItemTransfer.offered(stored(), inSpace));
        assertTrue(stored().awaitsDockingWhileDockedAt("chicomoztoc"));
        assertTrue(stored().awaitsDockingWhileDockedAt(null));
        assertFalse(stored().awaitsDockingWhileDockedAt(MARKET_ID));
        assertEquals(HeldItemTransfer.Result.UNREACHABLE, HeldItemTransfer.move(stored(), item, elsewhere, slots).result());
        assertEquals(HeldItemTransfer.Result.UNREACHABLE, HeldItemTransfer.move(stored(), item, inSpace, slots).result());
        assertEquals(List.of(), slots.calls);
        assertSame(item, slots.holderHolds);
    }

    @Test
    void movingOntoTheShipThatAlreadyHoldsItDoesNothing() {
        FakeSlots slots = new FakeSlots();

        assertEquals(HeldItemTransfer.Result.UNREACHABLE, HeldItemTransfer.move(stored(), item, new HeldItemTransfer.Destination(HOLDER_ID, MARKET_ID), slots).result());
        assertEquals(List.of(), slots.calls);
    }

    @Test
    void aTargetThatCannotTakeTheItemRefusesBeforeAnythingIsUnequipped() {
        FakeSlots slots = new FakeSlots();
        slots.refusal = "needs a crewed ship";

        HeldItemTransfer.Outcome outcome = HeldItemTransfer.move(stored(), item, DOCKED_THERE, slots);

        assertEquals(HeldItemTransfer.Result.TARGET_REFUSED, outcome.result());
        assertEquals("needs a crewed ship", outcome.refusal());
        assertEquals(List.of("refusal"), slots.calls);
    }

    @Test
    void anEmptyTargetSlotTakesTheItemFromTheHolder() {
        FakeSlots slots = new FakeSlots();

        HeldItemTransfer.Outcome outcome = HeldItemTransfer.move(stored(), item, DOCKED_THERE, slots);

        assertEquals(HeldItemTransfer.Result.MOVED, outcome.result());
        assertTrue(outcome.result().moved());
        assertNull(outcome.occupant());
        assertEquals(List.of("refusal", "occupant", "unequipHolder", "equipTarget"), slots.calls);
        assertSame(item, slots.targetHolds);
        assertNull(slots.holderHolds);
    }

    @Test
    void aFullTargetSlotSwapsItsItemOntoTheHolder() {
        FakeSlots slots = new FakeSlots();
        slots.targetHolds = occupant;

        HeldItemTransfer.Outcome outcome = HeldItemTransfer.move(stored(), item, DOCKED_THERE, slots);

        assertEquals(HeldItemTransfer.Result.SWAPPED, outcome.result());
        assertSame(occupant, outcome.occupant());
        assertSame(item, slots.targetHolds);
        assertSame(occupant, slots.holderHolds);
    }

    @Test
    void aFullTargetSlotWhoseItemTheHolderCannotUseBlocksTheMove() {
        FakeSlots slots = new FakeSlots();
        slots.targetHolds = occupant;
        slots.holderAccepts = false;

        HeldItemTransfer.Outcome outcome = HeldItemTransfer.move(stored(), item, DOCKED_THERE, slots);

        assertEquals(HeldItemTransfer.Result.SLOT_FULL, outcome.result());
        assertFalse(outcome.result().moved());
        assertSame(occupant, outcome.occupant());
        assertSame(occupant, slots.targetHolds);
        assertSame(item, slots.holderHolds);
        assertFalse(slots.calls.contains("unequipHolder"));
    }

    @Test
    void anOccupantTheHolderRefusesAfterTheMoveGoesToStorage() {
        FakeSlots slots = new FakeSlots();
        slots.targetHolds = occupant;
        slots.holderEquips = false;

        HeldItemTransfer.Outcome outcome = HeldItemTransfer.move(stored(), item, DOCKED_THERE, slots);

        assertEquals(HeldItemTransfer.Result.OCCUPANT_STORED, outcome.result());
        assertTrue(outcome.result().moved());
        assertSame(occupant, outcome.occupant());
        assertSame(item, slots.targetHolds);
        assertNull(slots.holderHolds);
    }

    @Test
    void aFailedUnequipStopsBeforeTheTargetChanges() {
        FakeSlots slots = new FakeSlots();
        slots.holderUnequips = false;

        HeldItemTransfer.Outcome outcome = HeldItemTransfer.move(stored(), item, DOCKED_THERE, slots);

        assertEquals(HeldItemTransfer.Result.FAILED, outcome.result());
        assertFalse(slots.calls.contains("equipTarget"));
        assertSame(item, slots.holderHolds);
        assertNull(slots.targetHolds);
    }

    @Test
    void aFailedEquipOnTheTargetPutsTheItemBackOnTheHolder() {
        FakeSlots slots = new FakeSlots();
        slots.targetEquips = false;

        HeldItemTransfer.Outcome outcome = HeldItemTransfer.move(stored(), item, DOCKED_THERE, slots);

        assertEquals(HeldItemTransfer.Result.FAILED, outcome.result());
        assertEquals(List.of("refusal", "occupant", "unequipHolder", "equipTarget", "equipHolder"), slots.calls);
        assertSame(item, slots.holderHolds);
        assertNull(slots.targetHolds);
    }

    @Test
    void reachFollowsWhereTheHolderIs() {
        assertEquals(HeldItem.Reach.IN_FLEET, heldIn(ShipPlace.Kind.PLAYER_FLEET).reach());
        assertEquals(HeldItem.Reach.STORED, stored().reach());
        assertEquals(HeldItem.Reach.OTHER_FLEET, heldIn(ShipPlace.Kind.OTHER_FLEET).reach());
        assertEquals(HeldItem.Reach.INDUSTRIAL_EVOLUTION, heldIn(ShipPlace.Kind.INDUSTRIAL_EVOLUTION).reach());
        assertEquals(HeldItem.Reach.DOCKED, heldIn(ShipPlace.Kind.DOCKED).reach());
        HeldItem lost = new HeldItem(new SocketCustody.Installation(HOLDER_ID, "socket"), null);
        assertEquals(HeldItem.Reach.LOST, lost.reach());
        assertNull(lost.member());
        assertFalse(heldIn(ShipPlace.Kind.PLAYER_FLEET).outsideFleet());
        assertTrue(lost.outsideFleet());
    }

    private final class FakeSlots implements HeldItemTransfer.Slots {

        private final List<String> calls = new ArrayList<>();
        private String refusal;
        private Item targetHolds;
        private Item holderHolds = item;
        private boolean holderAccepts = true;
        private boolean holderUnequips = true;
        private boolean holderEquips = true;
        private boolean targetEquips = true;

        @Override
        public String targetRefusal(Item incoming) {
            calls.add("refusal");
            return refusal;
        }

        @Override
        public Item targetOccupant() {
            calls.add("occupant");
            return targetHolds;
        }

        @Override
        public boolean holderAccepts(Item candidate) {
            calls.add("holderAccepts");
            return holderAccepts;
        }

        @Override
        public boolean unequipFromHolder() {
            calls.add("unequipHolder");
            if (!holderUnequips) {
                return false;
            }
            holderHolds = null;
            return true;
        }

        @Override
        public boolean equipOnTarget(Item incoming) {
            calls.add("equipTarget");
            if (!targetEquips) {
                return false;
            }
            targetHolds = incoming;
            return true;
        }

        @Override
        public boolean equipOnHolder(Item returning) {
            calls.add("equipHolder");
            if (!holderEquips || holderHolds != null) {
                return false;
            }
            holderHolds = returning;
            return true;
        }
    }
}
