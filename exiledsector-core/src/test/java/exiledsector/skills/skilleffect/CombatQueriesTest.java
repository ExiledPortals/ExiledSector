package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.CollisionGridAPI;
import com.fs.starfarer.api.combat.FighterWingAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class CombatQueriesTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private static CollisionGridAPI gridOf(Object... objects) {
        CollisionGridAPI grid = mock(CollisionGridAPI.class);
        when(grid.getCheckIterator(Mockito.any(), Mockito.anyFloat(), Mockito.anyFloat()))
                .thenAnswer(invocation -> List.of(objects).iterator());
        return grid;
    }

    @Test
    void shipsNearQueriesTheShipGridAroundThePointAndDropsRepeatsAndNonShips() {
        ShipAPI near = mock(ShipAPI.class);
        ShipAPI filteredOut = mock(ShipAPI.class);
        CollisionGridAPI grid = game.combat().shipGridOver(List.of(near, "not a ship", near, filteredOut));
        Vector2f point = new Vector2f(10f, 20f);

        List<ShipAPI> found = CombatQueries.shipsNear(point, 150f, ship -> ship != filteredOut);

        assertEquals(List.of(near), found);
        verify(grid).getCheckIterator(point, 300f, 300f);
    }

    @Test
    void aWholeShipIsNeitherStrikecraftNorAModuleOfAnotherShip() {
        ShipAPI ship = TestShip.create();
        ShipAPI fighter = TestShip.fighter().build();
        ShipAPI module = TestShip.ship().parentStation(ship).build();

        assertTrue(CombatQueries.isWholeShip(ship));
        assertFalse(CombatQueries.isWholeShip(fighter));
        assertFalse(CombatQueries.isWholeShip(module));
    }

    @Test
    void aModuleSharesAStationWithItsParentAndItsSiblingsButNotWithAnotherShip() {
        ShipAPI parent = TestShip.create();
        ShipAPI module = TestShip.ship().parentStation(parent).build();
        ShipAPI sibling = TestShip.ship().parentStation(parent).build();
        ShipAPI otherShip = TestShip.create();

        assertTrue(CombatQueries.isSameStation(module, parent));
        assertTrue(CombatQueries.isSameStation(parent, module));
        assertTrue(CombatQueries.isSameStation(module, sibling));
        assertFalse(CombatQueries.isSameStation(module, otherShip));
    }

    private static ShipAPI afterimage() {
        return TestShip.ship().variant(TestVariant.variant().tags(CombatQueries.AFTERIMAGE_TAG).build()).build();
    }

    private static ShipAPI liveShipOnSide(int owner) {
        return TestShip.ship().owner(owner).build();
    }

    @Test
    void gridQueriesNeverSeeAPhaseAfterimage() {
        ShipAPI ship = TestShip.ship().at(10f, 0f).build();
        ShipAPI afterimage = afterimage();
        CollisionGridAPI grid = game.combat().shipGridOver(List.of(afterimage, ship));

        assertEquals(List.of(ship), CombatQueries.shipsNear(new Vector2f(), 100f, other -> true));
        assertSame(ship, CombatQueries.nearestShip(new Vector2f(), 100f, other -> true));
        assertFalse(CombatQueries.anyNear(grid, new Vector2f(), 100f, other -> other == afterimage));
    }

    @Test
    void anAlliedShipIsAnotherLiveWarshipOfTheSameSideAndNeverAnAfterimage() {
        ShipAPI source = liveShipOnSide(0);
        ShipAPI ally = liveShipOnSide(0);
        ShipAPI enemy = liveShipOnSide(1);
        ShipAPI fighter = TestShip.fighter().build();
        ShipAPI wreck = TestShip.ship().hulk().build();
        ShipAPI afterimage = afterimage();

        assertTrue(CombatQueries.isAlliedShip(source, ally));
        assertFalse(CombatQueries.isAlliedShip(source, source));
        assertFalse(CombatQueries.isAlliedShip(source, enemy));
        assertFalse(CombatQueries.isAlliedShip(source, fighter));
        assertFalse(CombatQueries.isAlliedShip(source, wreck));
        assertFalse(CombatQueries.isAlliedShip(source, afterimage));
        assertTrue(CombatQueries.isAfterimage(afterimage));
        assertFalse(CombatQueries.isAfterimage(ally));
    }

    @Test
    void strikeCraftAreOwnedByTheirCarrier() {
        ShipAPI carrier = mock(ShipAPI.class);
        ShipAPI fighter = TestShip.fighter().build();
        FighterWingAPI wing = mock(FighterWingAPI.class);
        when(fighter.getWing()).thenReturn(wing);
        when(wing.getSourceShip()).thenReturn(carrier);
        ShipAPI orphan = TestShip.fighter().build();

        assertSame(carrier, CombatQueries.owningShip(fighter));
        assertSame(orphan, CombatQueries.owningShip(orphan));
        assertSame(carrier, CombatQueries.owningShip(carrier));
        assertNull(CombatQueries.owningShip(null));
    }

    @Test
    void anyNearStopsAtTheFirstMatch() {
        CollisionGridAPI grid = gridOf("a", "b", "c");

        assertTrue(CombatQueries.anyNear(grid, new Vector2f(), 50f, "b"::equals));
        assertFalse(CombatQueries.anyNear(grid, new Vector2f(), 50f, "z"::equals));
    }

    @Test
    void anyShipWithinSkipsNonShipsAndShipsOutsideTheRadius() {
        ShipAPI far = TestShip.ship().at(80f, 0f).build();
        ShipAPI close = TestShip.ship().at(30f, 0f).build();

        assertTrue(CombatQueries.anyShipNear(gridOf("not a ship", far), new Vector2f(), 50f, ship -> true));
        assertFalse(CombatQueries.anyShipWithin(gridOf("not a ship", far), new Vector2f(), 50f, ship -> true));
        assertTrue(CombatQueries.anyShipWithin(gridOf(far, close), new Vector2f(), 50f, ship -> true));
        assertFalse(CombatQueries.anyShipWithin(gridOf(far, close), new Vector2f(), 50f, ship -> ship == far));
    }
}
