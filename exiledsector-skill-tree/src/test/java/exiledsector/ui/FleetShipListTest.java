package exiledsector.ui;

import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.testkit.TestMember;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FleetShipListTest {

    private static final float CARD_HEIGHT = 100f;
    private static final float ROW_STEP = CARD_HEIGHT + FleetShipList.ROW_GAP;

    @Test
    void aFleetThatFitsShrinksTheListAndNeverScrolls() {
        FleetShipList.Layout layout = FleetShipList.layout(3, 2, CARD_HEIGHT, 1000f);

        assertFalse(layout.scrolls());
        assertEquals(3 * CARD_HEIGHT + 2 * FleetShipList.ROW_GAP, layout.innerHeight(), 0.001f);
        assertEquals(0f, layout.scrollOffset(), 0.001f);
    }

    @Test
    void aLongFleetScrollsTheShownShipToTheMiddle() {
        FleetShipList.Layout layout = FleetShipList.layout(20, 10, CARD_HEIGHT, 500f);

        assertTrue(layout.scrolls());
        assertEquals(500f, layout.innerHeight(), 0.001f);
        float shownShipCentre = 10 * ROW_STEP + CARD_HEIGHT / 2f;
        assertEquals(250f, shownShipCentre - layout.scrollOffset(), 0.001f);
    }

    @Test
    void shipsNearEitherEndStopTheScrollAtTheListEdge() {
        float rowsHeight = 20 * CARD_HEIGHT + 19 * FleetShipList.ROW_GAP;

        assertEquals(0f, FleetShipList.layout(20, 0, CARD_HEIGHT, 500f).scrollOffset(), 0.001f);
        assertEquals(rowsHeight - 500f, FleetShipList.layout(20, 19, CARD_HEIGHT, 500f).scrollOffset(), 0.001f);
    }

    @Test
    void anUnknownShownShipLeavesTheListAtTheTop() {
        assertEquals(0f, FleetShipList.layout(20, -1, CARD_HEIGHT, 500f).scrollOffset(), 0.001f);
    }

    @Test
    void linkedShipsJoinTheirParentsRowInFleetOrder() {
        FleetMemberAPI first = TestMember.member("first").build();
        FleetMemberAPI linked = TestMember.member("linked").build();
        FleetMemberAPI parent = TestMember.member("parent").build();
        FleetMemberAPI secondLinked = TestMember.member("secondLinked").build();
        Map<String, String> parentIds = Map.of("linked", "parent", "secondLinked", "parent");

        List<FleetShipList.ShipRow> rows = FleetShipList.rows(List.of(first, linked, parent, secondLinked), parentIds::get);

        assertEquals(2, rows.size());
        assertEquals(first, rows.get(0).member());
        assertEquals(List.of(), rows.get(0).linkedShips());
        assertEquals(parent, rows.get(1).member());
        assertEquals(2, rows.get(1).rosterIndex());
        assertEquals(List.of(linked, secondLinked), rows.get(1).linkedShips());
        assertEquals(1, FleetShipList.rowOf(rows, 3, List.of(first, linked, parent, secondLinked)));
    }

    @Test
    void aLinkedShipWhoseParentIsNotListedKeepsItsOwnRow() {
        FleetMemberAPI linked = TestMember.member("linked").build();

        List<FleetShipList.ShipRow> rows = FleetShipList.rows(List.of(linked), Map.of("linked", "away")::get);

        assertEquals(1, rows.size());
        assertEquals(linked, rows.get(0).member());
    }

    @Test
    void linkedCardsStackTwoHighBesideTheParentCard() {
        float linkedSize = FleetShipList.linkedCardSize(CARD_HEIGHT);

        assertEquals(CARD_HEIGHT, 2 * linkedSize + FleetShipList.LINKED_CARD_GAP, 0.001f);
        assertEquals(128f, FleetShipList.rowWidth(128f, CARD_HEIGHT, 0), 0.001f);
        assertEquals(128f + FleetShipList.CARD_GAP + linkedSize, FleetShipList.rowWidth(128f, CARD_HEIGHT, 2), 0.001f);
        assertEquals(128f + FleetShipList.CARD_GAP + 2 * linkedSize + FleetShipList.LINKED_CARD_GAP, FleetShipList.rowWidth(128f, CARD_HEIGHT, 3),
                0.001f);
    }
}
