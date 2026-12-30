package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.combat.listeners.CombatListenerManagerAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import exiledsector.skills.skilleffect.EngineArcs;
import exiledsector.skills.skilleffect.HitDamageRestorer;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DamageConversionListenerTest {

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    /**
     * @sps damage-conversion.energy-mount
     * @what Create an energy weapon slot of the requested size.
     * @params size - Mount size used by the conversion rule.
     * @sideEffects none
     * @returns A mock slot with the energy type and supplied size.
     */
    private static WeaponSlotAPI energyMount(WeaponSize size) {
        WeaponSlotAPI mount = mock(WeaponSlotAPI.class);
        when(mount.getWeaponType()).thenReturn(WeaponType.ENERGY);
        when(mount.getSlotSize()).thenReturn(size);
        return mount;
    }

    /**
     * @sps damage-conversion.shell
     * @what Model a projectile whose firing weapon identifies its energy mount.
     * @params size - Size of the firing weapon's slot.
     * @sideEffects none
     * @returns A projectile mock linked to its weapon and slot.
     */
    private static DamagingProjectileAPI shell(WeaponSize size) {
        WeaponSlotAPI mount = energyMount(size);
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getSlot()).thenReturn(mount);
        DamagingProjectileAPI projectile = mock(DamagingProjectileAPI.class);
        when(projectile.getWeapon()).thenReturn(weapon);
        return projectile;
    }

    /**
     * @sps damage-conversion.energy-hit
     * @what Model an energy hit with 100 base damage and a separate EMP component.
     * @params name - Hit label for Mockito failure messages.
     * @params emp - EMP damage before conversion.
     * @sideEffects none
     * @returns A damage mock that records setter calls and always reads back the original values.
     */
    private static DamageAPI energyHit(String name, float emp) {
        DamageAPI damage = mock(DamageAPI.class, name);
        when(damage.getType()).thenReturn(DamageType.ENERGY);
        when(damage.getBaseDamage()).thenReturn(100f);
        when(damage.getFluxComponent()).thenReturn(emp);
        return damage;
    }

    /**
     * @sps damage-conversion.small-energy-mount
     * @what Verify small energy shots and scripted arcs convert to EMP, a medium shot stays unchanged and the small shot resets on impact.
     * @params none
     * @pre TestGame has installed the combat engine.
     * @sideEffects Enables the conversion on the test ship and exercises the combat damage listener and its registered restorer.
     * @throws AssertionError - Damage or EMP changes differ from the expected conversion and restoration calls.
     */
    @Test
    void onlySmallEnergyMountsConvertTheirShotsAndChainedArcsToEmp() {
        CombatListenerManagerAPI listeners = game.combat().listeners();
        ShipAPI ownerShip = TestShip.create();
        String flag = OnHitSkillEffect.SMALL_ENERGY_MOUNT_DAMAGE_TO_EMP.damageConversion().flagKey();
        ownerShip.getMutableStats().getDynamic().getMod(flag).modifyFlat("test", 1f);
        DamagingProjectileAPI smallShot = shell(WeaponSize.SMALL);
        DamagingProjectileAPI mediumShot = shell(WeaponSize.MEDIUM);
        WeaponAPI shockRepeater = EngineArcs.scriptedWeapon(energyMount(WeaponSize.SMALL), new Vector2f(30f, -12f), new Vector2f(8f, 0f));
        when(ownerShip.getOwner()).thenReturn(0);
        List<WeaponAPI> weapons = List.of(smallShot.getWeapon(), mediumShot.getWeapon(), shockRepeater);
        when(ownerShip.getAllWeapons()).thenReturn(weapons);
        ShipAPI firstTarget = mock(ShipAPI.class);
        when(firstTarget.getLocation()).thenReturn(new Vector2f(400f, 0f));
        when(firstTarget.getOwner()).thenReturn(1);
        DamageConversionListener listener = new DamageConversionListener(ownerShip);

        DamageAPI smallHit = energyHit("small energy shot", 10f);
        listener.modifyDamageDealt(smallShot, firstTarget, smallHit, null, false);
        verify(smallHit).setDamage(0f);
        verify(smallHit).setFluxComponent(110f);

        HitDamageRestorer restorer = listeners.getListeners(HitDamageRestorer.class).get(0);
        restorer.reportDamageApplied(ownerShip, firstTarget, null);
        verify(smallHit).setDamage(100f);
        verify(smallHit).setFluxComponent(10f);

        DamageAPI mediumHit = energyHit("medium energy shot", 10f);
        listener.modifyDamageDealt(mediumShot, firstTarget, mediumHit, null, false);
        verify(mediumHit, never()).setDamage(anyFloat());
        verify(mediumHit, never()).setFluxComponent(anyFloat());
        verify(mediumHit, never()).setType(any());

        DamageAPI firstHit = energyHit("scripted arc", 50f);
        DamageAPI chainedHit = energyHit("chained arc", 50f);
        listener.modifyDamageDealt(EngineArcs.startingAt(ownerShip, new Vector2f(38f, -12f)), firstTarget, firstHit, null, false);
        listener.modifyDamageDealt(EngineArcs.startingAt(firstTarget, new Vector2f()), mock(ShipAPI.class), chainedHit, null, false);

        verify(firstHit).setDamage(0f);
        verify(firstHit).setFluxComponent(150f);
        verify(chainedHit).setDamage(0f);
        verify(chainedHit).setFluxComponent(150f);
    }
}
