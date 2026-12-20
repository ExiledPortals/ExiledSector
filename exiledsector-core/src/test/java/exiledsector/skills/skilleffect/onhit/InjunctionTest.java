package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class InjunctionTest {

    private static final Injunction.Slowdown RECHARGE_ONLY = new Injunction.Slowdown(5f, 0f);

    private static ShipAPI ship(int owner) {
        return TestShip.ship().owner(owner).build();
    }

    @Test
    void eachStackSlowsShipSystemRechargeByItsPercent() {
        ShipAPI target = ship(1);
        Injunction injunction = new Injunction(target);
        MutableShipStatsAPI stats = target.getMutableStats();

        injunction.gain(RECHARGE_ONLY);
        assertEquals(1.05f, stats.getSystemCooldownBonus().getMultBonus(Injunction.MOD_ID).getValue(), 1e-4f);
        assertEquals(1f / 1.05f, stats.getSystemRegenBonus().getMultBonus(Injunction.MOD_ID).getValue(), 1e-4f);

        injunction.advance(Injunction.SECONDS_BETWEEN_STACKS);
        injunction.gain(RECHARGE_ONLY);
        assertEquals(2, injunction.stacks());
        assertEquals(1.1f, stats.getSystemCooldownBonus().getMultBonus(Injunction.MOD_ID).getValue(), 1e-4f);
    }

    @Test
    void stacksWithAVentSlowdownAlsoSlowVentingAndLiftItWhenTheyExpire() {
        ShipAPI target = ship(1);
        Injunction injunction = new Injunction(target);
        MutableShipStatsAPI stats = target.getMutableStats();

        injunction.gain(new Injunction.Slowdown(5f, 5f));
        assertEquals(1f / 1.05f, stats.getVentRateMult().getMultStatMod(Injunction.MOD_ID).getValue(), 1e-4f);

        injunction.advance(Injunction.SECONDS_BETWEEN_STACKS);
        injunction.gain(RECHARGE_ONLY);
        assertEquals(5f, injunction.ventSlowdownPercent(), 1e-4f);
        assertEquals(10f, injunction.rechargeSlowdownPercent(), 1e-4f);

        injunction.advance(Injunction.STACK_SECONDS - Injunction.SECONDS_BETWEEN_STACKS);
        assertNull(stats.getVentRateMult().getMultStatMod(Injunction.MOD_ID));
        assertEquals(1.05f, stats.getSystemCooldownBonus().getMultBonus(Injunction.MOD_ID).getValue(), 1e-4f);
    }

    @Test
    void aShipGainsAtMostOneStackEachSecond() {
        Injunction injunction = new Injunction(ship(1));

        injunction.gain(RECHARGE_ONLY);
        injunction.advance(Injunction.SECONDS_BETWEEN_STACKS / 2f);
        injunction.gain(RECHARGE_ONLY);
        assertEquals(1, injunction.stacks());

        injunction.advance(Injunction.SECONDS_BETWEEN_STACKS / 2f);
        injunction.gain(RECHARGE_ONLY);
        assertEquals(2, injunction.stacks());
    }

    @Test
    void steadyHitsBuildUpToTheMaximumStacks() {
        Injunction injunction = new Injunction(ship(1));
        for (int stack = 0; stack < Injunction.MAX_STACKS + 3; stack++) {
            injunction.gain(RECHARGE_ONLY);
            injunction.advance(Injunction.SECONDS_BETWEEN_STACKS);
        }
        assertEquals(Injunction.MAX_STACKS - 1, injunction.stacks());
        injunction.gain(RECHARGE_ONLY);
        assertEquals(Injunction.MAX_STACKS, injunction.stacks());
        assertEquals(5f * Injunction.MAX_STACKS, injunction.rechargeSlowdownPercent(), 1e-4f);
    }

    @Test
    void expiredStacksLiftTheSlowdownAndTheDebuffRemovesItself() {
        ShipAPI target = ship(1);
        Injunction injunction = new Injunction(target);

        injunction.gain(RECHARGE_ONLY);
        injunction.advance(Injunction.STACK_SECONDS);
        assertEquals(0, injunction.stacks());
        assertNull(target.getMutableStats().getSystemCooldownBonus().getMultBonus(Injunction.MOD_ID));
        assertNull(target.getMutableStats().getSystemRegenBonus().getMultBonus(Injunction.MOD_ID));
        verify(target).removeListener(injunction);
    }

    @Test
    void ownEnergyWeaponHitsOnEnemyShipsInflictInjunction() {
        ShipAPI owner = ship(0);
        owner.getMutableStats().getDynamic().getMod(InjunctionListener.SLOWDOWN_PERCENT_KEY).modifyFlat("test", 5f);
        ShipAPI enemy = ship(1);
        when(enemy.getListeners(Injunction.class)).thenReturn(List.of());
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getType()).thenReturn(WeaponAPI.WeaponType.ENERGY);
        when(weapon.getShip()).thenReturn(owner);
        BeamAPI beam = mock(BeamAPI.class);
        when(beam.getWeapon()).thenReturn(weapon);

        new InjunctionListener(owner).modifyDamageDealt(beam, enemy, mock(DamageAPI.class), new Vector2f(), true);

        verify(enemy).addListener(any(Injunction.class));
        assertEquals(1.05f, enemy.getMutableStats().getSystemCooldownBonus().getMultBonus(Injunction.MOD_ID).getValue(), 1e-4f);
        assertTrue(enemy.getMutableStats().getVentRateMult().getMultMods().isEmpty());
    }

    @Test
    void anOwnerWithTheVentSlowdownAlsoSlowsTheTargetsVenting() {
        ShipAPI owner = ship(0);
        owner.getMutableStats().getDynamic().getMod(InjunctionListener.SLOWDOWN_PERCENT_KEY).modifyFlat("test", 5f);
        owner.getMutableStats().getDynamic().getMod(InjunctionListener.VENT_SLOWDOWN_PERCENT_KEY).modifyFlat("test", 5f);
        ShipAPI enemy = ship(1);
        when(enemy.getListeners(Injunction.class)).thenReturn(List.of());
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getType()).thenReturn(WeaponAPI.WeaponType.ENERGY);
        when(weapon.getShip()).thenReturn(owner);
        DamagingProjectileAPI bolt = mock(DamagingProjectileAPI.class);
        when(bolt.getWeapon()).thenReturn(weapon);

        new InjunctionListener(owner).modifyDamageDealt(bolt, enemy, mock(DamageAPI.class), new Vector2f(), false);

        assertEquals(1f / 1.05f, enemy.getMutableStats().getVentRateMult().getMultStatMod(Injunction.MOD_ID).getValue(), 1e-4f);
    }

    @Test
    void otherWeaponTypesStrikeCraftAndAlliesInflictNothing() {
        ShipAPI owner = ship(0);
        owner.getMutableStats().getDynamic().getMod(InjunctionListener.SLOWDOWN_PERCENT_KEY).modifyFlat("test", 5f);
        InjunctionListener listener = new InjunctionListener(owner);
        WeaponAPI ballistic = mock(WeaponAPI.class);
        when(ballistic.getType()).thenReturn(WeaponAPI.WeaponType.BALLISTIC);
        when(ballistic.getShip()).thenReturn(owner);
        DamagingProjectileAPI shell = mock(DamagingProjectileAPI.class);
        when(shell.getWeapon()).thenReturn(ballistic);
        WeaponAPI energy = mock(WeaponAPI.class);
        when(energy.getType()).thenReturn(WeaponAPI.WeaponType.ENERGY);
        when(energy.getShip()).thenReturn(owner);
        DamagingProjectileAPI bolt = mock(DamagingProjectileAPI.class);
        when(bolt.getWeapon()).thenReturn(energy);
        ShipAPI enemy = ship(1);
        ShipAPI enemyFighter = ship(1);
        when(enemyFighter.isFighter()).thenReturn(true);
        ShipAPI ally = ship(0);

        listener.modifyDamageDealt(shell, enemy, mock(DamageAPI.class), new Vector2f(), false);
        listener.modifyDamageDealt(bolt, enemyFighter, mock(DamageAPI.class), new Vector2f(), false);
        listener.modifyDamageDealt(bolt, ally, mock(DamageAPI.class), new Vector2f(), false);

        verify(enemy, never()).addListener(any());
        verify(enemyFighter, never()).addListener(any());
        verify(ally, never()).addListener(any());
    }
}
