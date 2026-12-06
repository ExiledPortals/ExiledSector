package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuraVisualsTest {

    private static final float EPSILON = 1e-3f;

    private static AuraVisuals.ShipAuras shownOn(ShipAPI ship, AuraSourceListener... listeners) {
        AuraVisuals.ShipAuras shipAuras = new AuraVisuals.ShipAuras(ship);
        shipAuras.listeners.addAll(List.of(listeners));
        shipAuras.refresh(true);
        return shipAuras;
    }

    @Test
    void eachSharedStatAuraWithAMagnitudeIsShownAtTheListenersRange() {
        ShipAPI ship = TestShip.ship().dynamic(Map.of(SharedStat.FLUX_CAPACITY.magnitudeKey(), 10f, SharedStat.TOP_SPEED.magnitudeKey(), 5f,
                AuraSourceListener.AURA_AREA_OF_EFFECT_PERCENT_KEY, 50f)).build();

        AuraVisuals.ShipAuras shipAuras = shownOn(ship, new SharedStatAuraListener(ship));

        assertEquals(Set.of(Aura.DISCIPLINE, Aura.HASTE), shipAuras.shown.keySet());
        assertEquals(SharedStatAuraListener.RANGE * 1.5f, shipAuras.shown.get(Aura.DISCIPLINE).radius, EPSILON);
        assertEquals(SharedStatAuraListener.RANGE * 1.5f, shipAuras.shown.get(Aura.HASTE).radius, EPSILON);
    }

    @Test
    void aBattlewideAuraHasNoRingRadius() {
        ShipAPI ship = TestShip.ship().dynamic(HarmonicTuningListener.UPKEEP_PERCENT_KEY, 10f).build();

        AuraVisuals.ShipAuras shipAuras = shownOn(ship, new HarmonicTuningListener(ship));

        assertFalse(Float.isFinite(shipAuras.shown.get(Aura.HARMONIC_TUNING).radius));
    }

    @Test
    void retreatingShipsShowNoAuras() {
        ShipAPI ship = TestShip.ship().retreating().dynamic(SharedStat.FLUX_CAPACITY.magnitudeKey(), 10f).build();

        assertTrue(shownOn(ship, new SharedStatAuraListener(ship)).shown.isEmpty());
    }

    @Test
    void auraNodesThatDoNothingShowNoGlow() {
        ShipAPI pristineShip = TestShip.ship().dynamic(DModAuraListener.ARMOR_PERCENT_PER_DMOD_KEY, 5f).build();
        ShipAPI nullifiedShip = TestShip.ship().dynamic(Map.of(SharedStat.FLUX_CAPACITY.magnitudeKey(), 10f,
                AuraSourceListener.AURA_EFFECT_PERCENT_KEY, -100f)).build();

        assertTrue(shownOn(pristineShip, new DModAuraListener(pristineShip)).shown.isEmpty());
        assertTrue(shownOn(nullifiedShip, new SharedStatAuraListener(nullifiedShip)).shown.isEmpty());
    }

    @Test
    void anAuraFadesOutAndIsDroppedOnceItStopsProjecting() {
        ShipAPI ship = TestShip.ship().dynamic(SharedStat.FLUX_CAPACITY.magnitudeKey(), 10f).build();
        AuraVisuals.ShipAuras shipAuras = shownOn(ship, new SharedStatAuraListener(ship));

        shipAuras.fade(AuraVisuals.FADE_SECONDS);
        assertEquals(1f, shipAuras.shown.get(Aura.DISCIPLINE).presence, EPSILON);

        shipAuras.refresh(false);
        shipAuras.fade(AuraVisuals.FADE_SECONDS / 2f);
        assertTrue(shipAuras.shown.containsKey(Aura.DISCIPLINE));
        shipAuras.fade(AuraVisuals.FADE_SECONDS / 2f);
        assertTrue(shipAuras.shown.isEmpty());
    }

    @Test
    void everyAuraHasAColourAndAnAuraSourceListenerThatProjectsIt() {
        for (Aura aura : Aura.values()) {
            assertNotNull(aura.colour(), aura.name());
            assertNotNull(aura.listenerType(), aura.name());
            assertTrue(AuraSourceListener.class.isAssignableFrom(aura.listenerType()), aura.name());
            assertFalse(aura.magnitudeKeys().isEmpty(), aura.name());
        }
    }

    @Test
    void ringThicknessGrowsWithTheRadiusUpToACap() {
        assertTrue(AuraVisuals.ringThickness(400f) < AuraVisuals.ringThickness(800f));
        assertEquals(AuraVisuals.ringThickness(2000f), AuraVisuals.ringThickness(4000f), EPSILON);
    }
}
