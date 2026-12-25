package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.listeners.DamageTakenModifier;
import exiledsector.SpecTraits;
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
        return StrikecraftLine.listener(PointDefenseWard.class, (strikecraft, carrier, value) -> new PointDefenseWard(value));
    }

    @Override
    public String modifyDamageTaken(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        if (!SpecTraits.isPointDefense(CombatQueries.weaponBehind(param))) {
            return null;
        }
        damage.getModifier().modifyMult(MOD_ID, SkillEffectSupport.reductionMult(reductionPercent));
        return MOD_ID;
    }
}
