package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.combat.AmmoTrackerAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.skills.skilleffect.logistics.FleetCrewLedger;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LiveMunitionsTest {

    private static final String MOD_ID = "exiledSector_liveMunitions_ship";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private CombatEngineAPI engine;
    private CargoAPI cargo;

    @BeforeEach
    void setUp() {
        engine = game.combat().inCampaign().engine();
        cargo = game.cargo();
        when(cargo.getCrew()).thenReturn(2);
    }

    private record Armed(ShipAPI ship, WeaponAPI launcher, MutableStat damage, StatBonus speed, HeartlessStacks stacks) {
    }

    private static Armed armed(float deathChancePerStack, int stackCount) {
        ShipAPI ship = TestShip.ship("ship")
                .dynamic(Map.of(LiveMunitionsListener.CREW_DEATH_CHANCE_PERCENT_PER_STACK_KEY, deathChancePerStack,
                        LiveMunitionsListener.MISSILE_DAMAGE_PERCENT_PER_STACK_KEY, 3f,
                        LiveMunitionsListener.MISSILE_SPEED_PERCENT_PER_STACK_KEY, 3f)).build();
        MutableShipStatsAPI stats = ship.getMutableStats();
        MutableStat damage = mock(MutableStat.class);
        StatBonus speed = mock(StatBonus.class);
        when(stats.getMissileWeaponDamageMult()).thenReturn(damage);
        when(stats.getMissileMaxSpeedBonus()).thenReturn(speed);

        WeaponAPI launcher = mock(WeaponAPI.class);
        when(launcher.getType()).thenReturn(WeaponAPI.WeaponType.MISSILE);
        when(launcher.usesAmmo()).thenReturn(true);
        when(launcher.getAmmo()).thenReturn(10);
        when(ship.getAllWeapons()).thenReturn(List.of(launcher));

        HeartlessStacks stacks = new HeartlessStacks(ship, new Random(1));
        when(ship.getListeners(HeartlessStacks.class)).thenReturn(List.of(stacks));
        for (int i = 0; i < stackCount; i++) {
            stacks.gain();
        }
        return new Armed(ship, launcher, damage, speed, stacks);
    }

    @Test
    void eachStackAddsMissileDamageAndSpeedWhileTheFleetHasCrew() {
        Armed armed = armed(3f, 2);
        LiveMunitionsListener listener = new LiveMunitionsListener(armed.ship(), new Random(1));

        listener.advance(0.016f);

        verify(armed.damage()).modifyPercent(MOD_ID, 6f);
        verify(armed.speed()).modifyPercent(MOD_ID, 6f);
    }

    @Test
    void missilesFiredKillCrewAtTheStackChanceUntilNobodyIsLeftThenTheBonusesStop() {
        Armed armed = armed(50f, 2);
        LiveMunitionsListener listener = new LiveMunitionsListener(armed.ship(), new Random(1));
        listener.advance(0.016f);

        when(armed.launcher().getAmmo()).thenReturn(5);
        listener.advance(0.016f);

        assertEquals(2, FleetCrewLedger.drain().sacrificed());
        verify(armed.damage()).unmodify(MOD_ID);
        verify(armed.speed()).unmodify(MOD_ID);
    }

    @Test
    void aMissileFiredInTheSameFrameAsAReloadStillCounts() {
        Armed armed = armed(50f, 2);
        AmmoTrackerAPI tracker = mock(AmmoTrackerAPI.class);
        when(tracker.getReloadSize()).thenReturn(3f);
        when(tracker.getReloadProgress()).thenReturn(0.9f);
        when(armed.launcher().getAmmoTracker()).thenReturn(tracker);
        when(armed.launcher().getMaxAmmo()).thenReturn(10);
        when(armed.launcher().getAmmo()).thenReturn(5);
        LiveMunitionsListener listener = new LiveMunitionsListener(armed.ship(), new Random(1));
        listener.advance(0.016f);

        when(tracker.getReloadProgress()).thenReturn(0.1f);
        when(armed.launcher().getAmmo()).thenReturn(7);
        listener.advance(0.016f);

        assertEquals(1, FleetCrewLedger.drain().sacrificed());
    }

    @Test
    void withoutStacksNobodyDiesAndNothingIsBoosted() {
        Armed armed = armed(100f, 0);
        LiveMunitionsListener listener = new LiveMunitionsListener(armed.ship(), new Random(1));
        listener.advance(0.016f);

        when(armed.launcher().getAmmo()).thenReturn(4);
        listener.advance(0.016f);

        assertEquals(0, FleetCrewLedger.drain().sacrificed());
        verify(armed.damage(), never()).modifyPercent(anyString(), anyFloat());
    }

    @Test
    void shipsOutsideThePlayersFleetNeverSpendItsCrew() {
        Armed armed = armed(100f, 1);
        when(armed.ship().getOwner()).thenReturn(1);
        LiveMunitionsListener listener = new LiveMunitionsListener(armed.ship(), new Random(1));
        listener.advance(0.016f);

        when(armed.launcher().getAmmo()).thenReturn(0);
        listener.advance(0.016f);

        assertEquals(0, FleetCrewLedger.drain().sacrificed());
        verify(armed.damage(), never()).unmodify(MOD_ID);
    }

    @Test
    void simulatorDeathsAreNeverChargedToTheFleet() {
        when(engine.isInCampaignSim()).thenReturn(true);
        Armed armed = armed(100f, 1);
        LiveMunitionsListener listener = new LiveMunitionsListener(armed.ship(), new Random(1));
        listener.advance(0.016f);

        when(armed.launcher().getAmmo()).thenReturn(9);
        listener.advance(0.016f);

        assertEquals(0, FleetCrewLedger.drain().sacrificed());
    }

    @Test
    void theCrewPoolIsCountedOncePerBattleAndSharedByEveryShip() {
        FleetCrewLedger first = FleetCrewLedger.forCurrentCombat();
        FleetCrewLedger second = FleetCrewLedger.forCurrentCombat();

        first.sacrifice();
        second.sacrifice();
        second.sacrifice();

        assertSame(first, second);
        assertFalse(first.hasCrew());
        assertEquals(2, FleetCrewLedger.drain().sacrificed());
    }
}
