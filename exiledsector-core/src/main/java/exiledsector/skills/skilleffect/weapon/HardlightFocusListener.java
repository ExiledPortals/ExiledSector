package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import com.fs.starfarer.api.combat.listeners.WeaponBaseRangeModifier;
import exiledsector.skills.skilleffect.ShipCombatListener;
import org.lwjgl.util.vector.Vector2f;

final class HardlightFocusListener extends ShipCombatListener implements WeaponBaseRangeModifier, DamageDealtModifier {

    private static final String MOD_ID_PREFIX = "exiledSector_hardlightFocus_";

    HardlightFocusListener(ShipAPI ownerShip) {
        super(ownerShip, MOD_ID_PREFIX);
    }

    /*
     * @sps hardlight-focus.range-percent
     * @what Leave percentage range unchanged so Hardlight Focus can apply its range adjustment as a flat amount.
     * @params ship - Ship being evaluated, unused for the percentage component.
     * @params weapon - Weapon being evaluated, unused for the percentage component.
     * @sideEffects none
     * @returns Zero percent for every ship and weapon.
     */
    @Override
    public float getWeaponBaseRangePercentMod(ShipAPI ship, WeaponAPI weapon) {
        return 0f;
    }

    @Override
    public float getWeaponBaseRangeMultMod(ShipAPI ship, WeaponAPI weapon) {
        return 1f;
    }

    @Override
    public float getWeaponBaseRangeFlatMod(ShipAPI ship, WeaponAPI weapon) {
        if (weapon.getSlot() == null || !weapon.isBeam() || magnitude(HardlightFocus.DAMAGE_PERCENT_PER_RANGE_KEY) <= 0f) {
            return 0f;
        }
        float excessRange = HardlightFocus.excessRange(weapon.getSpec());
        return excessRange > 0f ? -excessRange : 0f;
    }

    @Override
    public String modifyDamageDealt(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        if (!(param instanceof BeamAPI beam) || beam.getWeapon() == null) {
            return null;
        }
        float damagePercent = HardlightFocus.damagePercent(beam.getWeapon().getSpec(), magnitude(HardlightFocus.DAMAGE_PERCENT_PER_RANGE_KEY));
        if (damagePercent <= 0f) {
            return null;
        }
        damage.getModifier().modifyMult(modId, 1f + damagePercent / 100f);
        return modId;
    }
}
