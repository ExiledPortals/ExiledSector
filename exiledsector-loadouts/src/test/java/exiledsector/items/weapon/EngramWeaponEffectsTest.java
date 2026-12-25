package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponAPI.DerivedWeaponStatsAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.skills.skilleffect.WeaponLocalMagnitudes;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestWeaponSpec;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class EngramWeaponEffectsTest {

    private static final float TOLERANCE = 0.0001f;

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private ShipAPI ownerShip;
    private ShipAPI enemyShip;

    @BeforeEach
    void setUp() {
        game.combat().elapsed(0f);
        ownerShip = TestShip.ship("owner").stat(MutableShipStatsAPI::getBallisticRoFMult, 1f).build();
        enemyShip = TestShip.ship("enemy").enemy().stat(MutableShipStatsAPI::getMaxSpeed, 100f).stat(MutableShipStatsAPI::getMaxTurnRate, 50f).build();
    }

    private WeaponAPI weapon(String weaponId) {
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getId()).thenReturn(weaponId);
        when(weapon.getShip()).thenReturn(ownerShip);
        when(weapon.getType()).thenReturn(WeaponType.BALLISTIC);
        return weapon;
    }

    private static DamagingProjectileAPI shotFrom(WeaponAPI weapon) {
        DamagingProjectileAPI shot = mock(DamagingProjectileAPI.class);
        when(shot.getWeapon()).thenReturn(weapon);
        return shot;
    }

    private static void hit(DamageDealtModifier listener, WeaponAPI weapon, ShipAPI target, boolean shieldHit) {
        listener.modifyDamageDealt(shotFrom(weapon), target, mock(DamageAPI.class), new Vector2f(), shieldHit);
    }

    @Test
    void snareStacksSlowTheTargetUpToTheirCapAndLapseTogether() {
        for (int i = 0; i < SnareStacks.MAX_STACKS + 2; i++) {
            SnareStacks.addTo(enemyShip);
        }

        SnareStacks stacks = enemyShip.getListeners(SnareStacks.class).get(0);
        assertEquals(SnareStacks.MAX_STACKS, stacks.stackCount());
        assertEquals(90f, enemyShip.getMutableStats().getMaxSpeed().getModifiedValue(), TOLERANCE);
        assertEquals(45f, enemyShip.getMutableStats().getMaxTurnRate().getModifiedValue(), TOLERANCE);

        game.combat().advance(SnareStacks.STACK_SECONDS + 0.01f);
        stacks.advance(0.01f);

        assertEquals(100f, enemyShip.getMutableStats().getMaxSpeed().getModifiedValue(), TOLERANCE);
        assertFalse(enemyShip.hasListenerOfClass(SnareStacks.class));
    }

    @Test
    void onlyHitsFromTheSnaringWeaponAddStacks() {
        WeaponAPI snaringGun = weapon("snaring");
        WeaponAPI plainGun = weapon("plain");
        UnlockedWeaponCombatLine.snareStacks().install(ownerShip, snaringGun, 1f);
        SnareListener listener = ownerShip.getListeners(SnareListener.class).get(0);

        hit(listener, plainGun, enemyShip, false);
        assertFalse(enemyShip.hasListenerOfClass(SnareStacks.class));
        hit(listener, snaringGun, enemyShip, true);
        assertEquals(1, enemyShip.getListeners(SnareStacks.class).get(0).stackCount());
    }

    @Test
    void theRateScaledChanceCutsTheSystemCooldownWhenItRolls() {
        ShipSystemAPI system = mock(ShipSystemAPI.class);
        when(system.getCooldownRemaining()).thenReturn(5f);
        ShipAPI systemShip = TestShip.ship("system").system(system).stat(MutableShipStatsAPI::getBallisticRoFMult, 1f).build();
        ownerShip = systemShip;
        WeaponAPI gun = weapon("gun");
        DerivedWeaponStatsAPI derivedStats = mock(DerivedWeaponStatsAPI.class);
        when(derivedStats.getRoF()).thenReturn(2f);
        when(gun.getDerivedStats()).thenReturn(derivedStats);
        WeaponLocalMagnitudes.add(systemShip, gun.getId(), SystemCooldownListener.RATE_SCALED_CHANCE_KEY, 10f);

        hit(new SystemCooldownListener(systemShip, () -> 0.06), gun, enemyShip, false);
        verify(system, never()).setCooldownRemaining(anyFloat());
        hit(new SystemCooldownListener(systemShip, () -> 0.04), gun, enemyShip, false);
        verify(system).setCooldownRemaining(5f - SystemCooldownListener.COOLDOWN_CUT_SECONDS);
    }

    @Test
    void theFlatChanceIsNotScaledAndAReadySystemIsLeftAlone() {
        ShipSystemAPI system = mock(ShipSystemAPI.class);
        ShipAPI systemShip = TestShip.ship("system").system(system).build();
        ownerShip = systemShip;
        WeaponAPI gun = weapon("gun");
        WeaponLocalMagnitudes.add(systemShip, gun.getId(), SystemCooldownListener.CARRIER_CHANCE_KEY, 5f);
        SystemCooldownListener listener = new SystemCooldownListener(systemShip, () -> 0.049);

        hit(listener, gun, enemyShip, false);
        verify(system, never()).setCooldownRemaining(anyFloat());
        when(system.getCooldownRemaining()).thenReturn(0.5f);
        hit(listener, gun, enemyShip, false);
        verify(system).setCooldownRemaining(0f);
    }

    @Test
    void aShieldHitRaisesShieldDamageTakenAndOnlyTheStrongestDebuffHolds() {
        WeaponAPI strongGun = weapon("strong");
        WeaponAPI weakGun = weapon("weak");
        WeaponLocalMagnitudes.add(ownerShip, strongGun.getId(), TargetDebuffListener.SHIELD_DAMAGE_TAKEN_KEY, 10f);
        WeaponLocalMagnitudes.add(ownerShip, weakGun.getId(), TargetDebuffListener.SHIELD_DAMAGE_TAKEN_KEY, 7f);
        TargetDebuffListener listener = new TargetDebuffListener(ownerShip);

        hit(listener, strongGun, enemyShip, false);
        assertEquals(1f, enemyShip.getMutableStats().getShieldDamageTakenMult().getModifiedValue(), TOLERANCE);
        hit(listener, strongGun, enemyShip, true);
        hit(listener, weakGun, enemyShip, true);
        assertEquals(1.1f, enemyShip.getMutableStats().getShieldDamageTakenMult().getModifiedValue(), TOLERANCE);
    }

    @Test
    void aHullOrArmorHitLowersEveryWeaponTypeTheTargetFires() {
        WeaponAPI gun = weapon("gun");
        WeaponLocalMagnitudes.add(ownerShip, gun.getId(), TargetDebuffListener.DAMAGE_DEALT_KEY, 8f);
        TargetDebuffListener listener = new TargetDebuffListener(ownerShip);

        hit(listener, gun, enemyShip, true);
        assertEquals(1f, enemyShip.getMutableStats().getEnergyWeaponDamageMult().getModifiedValue(), TOLERANCE);
        hit(listener, gun, enemyShip, false);

        MutableShipStatsAPI enemyStats = enemyShip.getMutableStats();
        assertEquals(0.92f, enemyStats.getBallisticWeaponDamageMult().getModifiedValue(), TOLERANCE);
        assertEquals(0.92f, enemyStats.getEnergyWeaponDamageMult().getModifiedValue(), TOLERANCE);
        assertEquals(0.92f, enemyStats.getMissileWeaponDamageMult().getModifiedValue(), TOLERANCE);
    }

    @Test
    void aKillRefundsPartOfEachNewShotsFluxAndSpeedsUpTheCooldownForAWhile() {
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        when(flux.getCurrFlux()).thenReturn(500f);
        ownerShip = TestShip.ship("owner").fluxTracker(flux).build();
        WeaponAPI gun = weapon("gun");
        when(gun.getFluxCostToFire()).thenReturn(100f);
        when(gun.getCooldownRemaining()).thenReturn(1f);
        UnlockedWeaponCombatLine.killFrenzy(KillFrenzyListener.FIRE_RATE_KEY).install(ownerShip, gun, 20f);
        UnlockedWeaponCombatLine.killFrenzy(KillFrenzyListener.FLUX_COST_KEY).install(ownerShip, gun, 10f);
        KillFrenzyListener listener = ownerShip.getListeners(KillFrenzyListener.class).get(0);

        when(gun.isFiring()).thenReturn(true);
        listener.advance(0.1f);
        verify(flux, never()).decreaseFlux(anyFloat());

        when(gun.isFiring()).thenReturn(false);
        listener.onKill(enemyShip);
        assertTrue(listener.frenzied());
        listener.advance(0.1f);
        verify(gun).setRemainingCooldownTo(1f - 0.1f * 0.2f);
        when(gun.isFiring()).thenReturn(true);
        listener.advance(0.1f);
        listener.advance(0.1f);
        verify(flux).decreaseFlux(10f);

        listener.advance(KillFrenzyListener.FRENZY_SECONDS);
        assertFalse(listener.frenzied());
    }

    @Test
    void aZeroWeightRowIsRegisteredButNeverRolls() throws Exception {
        UnlockedWeaponFixtures.install(TestWeaponSpec.weapon("lightmortar").build());
        UnlockedWeapons.EFFECTS.register();
        UnlockedWeapons.POOL.register(new JSONArray()
                .put(row("UW_ROLLS", "100"))
                .put(row("UW_GRANTED_ONLY", "0")));

        assertNotNull(ItemModifiers.get("UW_GRANTED_ONLY"));
        assertEquals(1, UnlockedWeapons.POOL.prefixes().size());
        assertEquals("UW_ROLLS", UnlockedWeapons.POOL.prefixes().get(0).modifier().id());
    }

    private static JSONObject row(String modifierId, String weight) throws Exception {
        return new JSONObject().put("id", modifierId).put("affix", "prefix").put("scopes", "unlocked_weapon")
                .put("lines", "UNLOCKED_WEAPON_DAMAGE_PERCENT:5:10").put("name", "").put("tags", "").put("weight", weight).put("requires", "");
    }
}
