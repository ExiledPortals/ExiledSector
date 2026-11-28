package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.skilleffect.CombatEngineExtension;
import exiledsector.skills.skilleffect.CombatTestShips;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SoulStealerListenerTest {

    private static final String MOD_ID = "exiledSector_soulStealer_gazer";

    @RegisterExtension
    final CombatEngineExtension combat = new CombatEngineExtension();
    private final FakeStardust stardust = new FakeStardust();
    private final ShipAPI ship = CombatTestShips.shipWithDeepStats().id("gazer").alive()
            .dynamic(SoulStealerListener.DAMAGE_PERCENT_PER_MOTE_KEY, 0.5f)
            .dynamic(SoulStealerListener.MOTES_PER_KILL_KEY, 20f).build();

    @Test
    void energyAndMissileDamageGrowWithEachMote() {
        stardust.give(ship, 30);

        new SoulStealerListener(ship, stardust).advance(0.1f);

        verify(ship.getMutableStats().getEnergyWeaponDamageMult()).modifyPercent(MOD_ID, 15f);
        verify(ship.getMutableStats().getMissileWeaponDamageMult()).modifyPercent(MOD_ID, 15f);
    }

    @Test
    void theDamageBonusStopsAtItsMaximum() {
        stardust.give(ship, 200);

        new SoulStealerListener(ship, stardust).advance(0.1f);

        verify(ship.getMutableStats().getEnergyWeaponDamageMult()).modifyPercent(MOD_ID, SoulStealerListener.MAX_DAMAGE_PERCENT);
    }

    @Test
    void killingAShipSpawnsMotesByItsHullSizeAndStealsItsStardust() {
        FakeStardust.Swarm swarm = stardust.give(ship, 10);
        Vector2f wreck = new Vector2f(300f, 400f);
        ShipAPI victim = CombatTestShips.ship().hullSize(HullSize.CRUISER).at(wreck).build();
        when(victim.getCollisionRadius()).thenReturn(150f);
        FakeStardust.Swarm victimSwarm = stardust.give(victim, 25);

        new SoulStealerListener(ship, stardust).onKill(victim);

        assertEquals(60, swarm.spawnedMotes);
        assertSame(wreck, swarm.spawnCenter);
        assertEquals(150f, swarm.spawnRadius, 1e-4f);
        assertEquals(95, swarm.activeMotes);
        assertEquals(0, victimSwarm.activeMotes);
    }
}
