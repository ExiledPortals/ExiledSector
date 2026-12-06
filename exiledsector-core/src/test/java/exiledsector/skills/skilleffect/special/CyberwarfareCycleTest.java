package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CyberwarfareCycleTest {

    private static ShipAPI ship(float sotfCooldownMult) {
        return ship(sotfCooldownMult, 1f);
    }

    private static ShipAPI ship(float sotfCooldownMult, float sotfPenetrationMult) {
        ShipAPI ship = mock(ShipAPI.class);
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class, RETURNS_DEEP_STUBS);
        when(stats.getDynamic().getValue(anyString(), anyFloat())).thenReturn(1f);
        when(stats.getDynamic().getValue(CyberwarfareTakeover.COOLDOWN_STAT, 1f)).thenReturn(sotfCooldownMult);
        when(stats.getDynamic().getValue(CyberwarfareTakeover.PENETRATION_STAT, 1f)).thenReturn(sotfPenetrationMult);
        when(ship.getMutableStats()).thenReturn(stats);
        when(ship.getId()).thenReturn("ship");
        return ship;
    }

    @Test
    void everyCycleStartsHalfCharged() {
        ShipAPI ship = ship(1f);

        CyberwarfareCycle cycle = new CyberwarfareCycle(CyberwarfareAttack.MAKESHIFT_SUITE, ship, 0f);

        assertEquals(0.5f, cycle.chargedShare(ship, 0f), 1e-6f);
        assertFalse(cycle.ready());
    }

    @Test
    void onlyTheTakenOverSotfAttacksReadSotfsCooldownAndPenetrationStats() {
        ShipAPI ship = ship(0.5f, 1.3f);

        assertEquals(CyberwarfareAttack.MAKESHIFT_SUITE.baseCooldownSeconds(),
                new CyberwarfareCycle(CyberwarfareAttack.MAKESHIFT_SUITE, ship, 0f).cooldown(ship, 0f), 1e-6f);
        assertEquals(CyberwarfareAttack.SHIP_INTRUSION.baseCooldownSeconds() * 0.5f, new CyberwarfareCycle(CyberwarfareAttack.SHIP_INTRUSION, ship, 0f).cooldown(ship, 0f), 1e-6f);
        assertEquals(1f, new CyberwarfareCycle(CyberwarfareAttack.MAKESHIFT_SUITE, ship, 0f).penetration(ship), 1e-6f);
        assertEquals(1.3f, new CyberwarfareCycle(CyberwarfareAttack.SHIP_INTRUSION, ship, 0f).penetration(ship), 1e-6f);
    }

    @Test
    void reducedIntrusionCooldownLeavesFighterOverrideAlone() {
        ShipAPI ship = ship(1f);

        assertEquals(CyberwarfareAttack.SHIP_INTRUSION.baseCooldownSeconds() * 0.8f,
                new CyberwarfareCycle(CyberwarfareAttack.SHIP_INTRUSION, ship, 20f).cooldown(ship, 20f), 1e-6f);
        assertEquals(CyberwarfareAttack.FIGHTER_OVERRIDE.baseCooldownSeconds(), new CyberwarfareCycle(CyberwarfareAttack.FIGHTER_OVERRIDE, ship, 20f).cooldown(ship, 20f), 1e-6f);
    }

    @Test
    void aCycleCountsDownToReadyAndRestartsAtItsFullCooldown() {
        ShipAPI ship = ship(1f);
        CyberwarfareCycle cycle = new CyberwarfareCycle(CyberwarfareAttack.FIGHTER_OVERRIDE, ship, 0f);

        cycle.countDown(CyberwarfareAttack.FIGHTER_OVERRIDE.baseCooldownSeconds());
        assertTrue(cycle.ready());
        assertEquals(1f, cycle.chargedShare(ship, 0f), 1e-6f);

        cycle.restart(ship, 0f);
        assertEquals(0f, cycle.chargedShare(ship, 0f), 1e-6f);
        cycle.makeReady();
        assertTrue(cycle.ready());
    }

    @Test
    void onlyAttacksWithAProfileAreIntrusions() {
        assertTrue(CyberwarfareAttack.MAKESHIFT_SUITE.intrusion());
        assertTrue(CyberwarfareAttack.SHIP_INTRUSION.intrusion());
        assertFalse(CyberwarfareAttack.FIGHTER_OVERRIDE.intrusion());
        assertEquals("combat.intrusion.fighter.selectTarget", CyberwarfareAttack.FIGHTER_OVERRIDE.statusKey("selectTarget"));
        assertEquals("combat.intrusion.selectTarget", CyberwarfareAttack.SHIP_INTRUSION.statusKey("selectTarget"));
    }

    @Test
    void eachCycleThrottlesItsOwnTargetSearch() {
        ShipAPI ship = ship(1f);
        CyberwarfareCycle shipIntrusion = new CyberwarfareCycle(CyberwarfareAttack.SHIP_INTRUSION, ship, 0f);
        CyberwarfareCycle fighterOverride = new CyberwarfareCycle(CyberwarfareAttack.FIGHTER_OVERRIDE, ship, 0f);

        shipIntrusion.searchAgainIn(IntrusionListener.TARGET_SEARCH_SECONDS);

        assertFalse(shipIntrusion.targetSearchDue());
        assertTrue(fighterOverride.targetSearchDue());
        shipIntrusion.tickTargetSearch(IntrusionListener.TARGET_SEARCH_SECONDS);
        assertTrue(shipIntrusion.targetSearchDue());
    }

    @Test
    void reducedIntrusionCooldownShortensEveryIntrusionDownToItsFloor() {
        assertEquals(1f, CyberwarfareCycle.reducedCooldownShare(0f), 1e-6f);
        assertEquals(0.8f, CyberwarfareCycle.reducedCooldownShare(20f), 1e-6f);
        assertEquals(CyberwarfareCycle.MIN_COOLDOWN_SHARE, CyberwarfareCycle.reducedCooldownShare(150f), 1e-6f);
    }
}
