package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.compat.NightcrossStardust;
import exiledsector.skills.skilleffect.CombatEngineExtension;
import exiledsector.skills.skilleffect.CombatTestShips;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.AdditionalMatchers;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RageFueledListenerTest {

    private static final String MOD_ID = "exiledSector_rageFueled_gazer";

    @RegisterExtension
    final CombatEngineExtension combat = new CombatEngineExtension();
    private final MutableStat regeneration = mock(MutableStat.class);

    private ShipAPI ship(float fluxLevel, float hullLevel) {
        CombatTestShips.ShipBuilder builder = CombatTestShips.ship().id("gazer").alive()
                .dynamic(RageFueledListener.FLUX_LEVEL_REGENERATION_PERCENT_KEY, 30f)
                .dynamic(RageFueledListener.MISSING_HULL_REGENERATION_PERCENT_KEY, 30f);
        when(builder.dynamicStats().getStat(NightcrossStardust.REGENERATION_STAT)).thenReturn(regeneration);
        ShipAPI ship = builder.build();
        when(ship.getFluxLevel()).thenReturn(fluxLevel);
        when(ship.getHullLevel()).thenReturn(hullLevel);
        return ship;
    }

    @Test
    void stardustRegenerationScalesWithFluxLevelAndMissingHull() {
        new RageFueledListener(ship(0.5f, 0.65f), new FakeStardust(), new Random()).advance(0.1f);

        verify(regeneration).modifyPercent(eq(MOD_ID + "_fluxLevel"), AdditionalMatchers.eq(15f, 1e-3f));
        verify(regeneration).modifyPercent(eq(MOD_ID + "_missingHull"), AdditionalMatchers.eq(15f, 1e-3f));
    }

    @Test
    void anUndamagedShipAtZeroFluxGetsNoBonus() {
        new RageFueledListener(ship(0f, 1f), new FakeStardust(), new Random()).advance(0.1f);

        verify(regeneration).unmodifyPercent(MOD_ID + "_fluxLevel");
        verify(regeneration).unmodifyPercent(MOD_ID + "_missingHull");
    }

    @Test
    void missingHullReachesItsFullShareAtThirtyPercentHull() {
        assertEquals(0f, RageFueledListener.missingHullShare(1f), 1e-4f);
        assertEquals(0.5f, RageFueledListener.missingHullShare(0.65f), 1e-4f);
        assertEquals(1f, RageFueledListener.missingHullShare(0.3f), 1e-4f);
        assertEquals(1f, RageFueledListener.missingHullShare(0.1f), 1e-4f);
    }
}
