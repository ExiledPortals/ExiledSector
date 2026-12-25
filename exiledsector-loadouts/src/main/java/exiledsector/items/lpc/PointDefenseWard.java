package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.listeners.DamageTakenModifier;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import org.lwjgl.util.vector.Vector2f;

final class PointDefenseWard implements DamageTakenModifier {

    private static final String MOD_ID = "exiledSector_unlockedLpcPointDefenseWard";

    private final float reductionPercent;

    PointDefenseWard(float reductionPercent) {
        this.reductionPercent = reductionPercent;
    }

    static StrikecraftLine line() {
        return (strikecraft, carrier, modId, value) -> {
            if (value > 0f && !strikecraft.hasListenerOfClass(PointDefenseWard.class)) {
                strikecraft.addListener(new PointDefenseWard(value));
            }
        };
    }

    static boolean isPointDefense(WeaponAPI weapon) {
        return weapon != null && (weapon.hasAIHint(AIHints.PD) || weapon.hasAIHint(AIHints.PD_ONLY));
    }

    @Override
    public String modifyDamageTaken(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        if (!isPointDefense(CombatQueries.weaponBehind(param))) {
            return null;
        }
        damage.getModifier().modifyMult(MOD_ID, SkillEffectSupport.reductionMult(reductionPercent));
        return MOD_ID;
    }
}
