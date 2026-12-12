package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import exiledsector.compat.SecretsOfTheFrontierCompat;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.magiclib.util.MagicRender;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

class ConcordAfterimagesTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private MockedStatic<MagicRender> magicRender;

    @BeforeEach
    void mockMagicRender() {
        magicRender = Mockito.mockStatic(MagicRender.class);
    }

    @AfterEach
    void closeMagicRender() {
        magicRender.close();
    }

    @Test
    void attachesToAShipWhoseSystemIsConcordShift() {
        ShipAPI ship = concordShiftShip().build();

        ConcordAfterimages.attach(ship);

        assertEquals(1, ship.getListeners(ConcordAfterimages.class).size());
    }

    @Test
    void attachesOnlyOnce() {
        ShipAPI ship = concordShiftShip().build();

        ConcordAfterimages.attach(ship);
        ConcordAfterimages.attach(ship);

        assertEquals(1, ship.getListeners(ConcordAfterimages.class).size());
    }

    @Test
    void skipsAShipWhoseSystemIsSomethingElse() {
        ShipAPI ship = TestShip.ship().system(systemWithId("burndrive")).build();

        ConcordAfterimages.attach(ship);

        assertTrue(ship.getListeners(ConcordAfterimages.class).isEmpty());
    }

    @Test
    void skipsAShipWhoseSotfHullModAlreadyDrawsAfterimages() {
        ShipAPI sierra = concordShiftShip().variant(TestVariant.variant().permaMods("sotf_sierrasconcord").build()).build();
        ShipAPI phantasmal = concordShiftShip().variant(TestVariant.variant().permaMods("sotf_phantasmalship").build()).build();

        ConcordAfterimages.attach(sierra);
        ConcordAfterimages.attach(phantasmal);

        assertTrue(sierra.getListeners(ConcordAfterimages.class).isEmpty());
        assertTrue(phantasmal.getListeners(ConcordAfterimages.class).isEmpty());
    }

    @Test
    void skipsAHullTaggedToHaveNoAfterimages() {
        ShipAPI ship = concordShiftShip()
                .variant(TestVariant.of(TestHullSpec.hullSpec().tags(ConcordAfterimages.NO_AFTERIMAGES_HULL_TAG).build()))
                .build();

        ConcordAfterimages.attach(ship);

        assertTrue(ship.getListeners(ConcordAfterimages.class).isEmpty());
    }

    @Test
    void leavesAnAfterimageEveryIntervalWhilePhased() {
        when(game.settings().getSprite(Mockito.<String>any())).thenReturn(mock(SpriteAPI.class));
        ShipAPI ship = withSprite(concordShiftShip().phased().build());
        ConcordAfterimages afterimages = new ConcordAfterimages(ship);

        afterimages.advance(ConcordAfterimages.SECONDS_BETWEEN_AFTERIMAGES / 2f);
        afterimages.advance(ConcordAfterimages.SECONDS_BETWEEN_AFTERIMAGES / 2f);
        afterimages.advance(ConcordAfterimages.SECONDS_BETWEEN_AFTERIMAGES);

        magicRender.verify(() -> MagicRender.battlespace(any(), any(), any(), any(), any(), anyFloat(), anyFloat(),
                eq(ConcordAfterimages.SIERRA_AFTERIMAGE_COLOR), anyBoolean(), anyFloat(), anyFloat(), anyFloat(), anyFloat(),
                anyFloat(), anyFloat(), anyFloat(), anyFloat(), any()), times(2));
    }

    @Test
    void leavesNoAfterimageWhileUnphased() {
        ShipAPI ship = withSprite(concordShiftShip().build());
        ConcordAfterimages afterimages = new ConcordAfterimages(ship);

        afterimages.advance(ConcordAfterimages.SECONDS_BETWEEN_AFTERIMAGES * 3f);

        magicRender.verifyNoInteractions();
    }

    private static TestShip concordShiftShip() {
        return TestShip.ship().system(systemWithId(SecretsOfTheFrontierCompat.CONCORD_SHIFT_SYSTEM_ID));
    }

    private static ShipSystemAPI systemWithId(String systemId) {
        ShipSystemAPI shipSystem = mock(ShipSystemAPI.class);
        when(shipSystem.getId()).thenReturn(systemId);
        return shipSystem;
    }

    private static ShipAPI withSprite(ShipAPI ship) {
        SpriteAPI shipSprite = mock(SpriteAPI.class);
        when(shipSprite.getWidth()).thenReturn(64f);
        when(shipSprite.getHeight()).thenReturn(96f);
        when(ship.getSpriteAPI()).thenReturn(shipSprite);
        return ship;
    }
}
