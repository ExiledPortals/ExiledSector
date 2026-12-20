package exiledsector.skills.skilleffect.fighter;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.DamageTakenModifier;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;

final class WingNumbersDamageListener implements DamageTakenModifier {

    static final String REDUCTION_PERCENT_PER_FIGHTER_KEY = "exiledSector_wingNumbersReductionPercentPerFighter";
    static final String REDUCTION_MOD_ID = "exiledSector_wingNumbersDamageTaken";
    static final float MAX_REDUCTION_PERCENT = 80f;

    private final ShipAPI fighter;
    private final ShipAPI carrier;
    private final WingMemberCache wingMembers = new WingMemberCache();

    WingNumbersDamageListener(ShipAPI fighter, ShipAPI carrier) {
        this.fighter = fighter;
        this.carrier = carrier;
    }

    static float damageTakenMult(float reductionPercentPerFighter, int livingFighters) {
        float reductionPercent = Math.min(MAX_REDUCTION_PERCENT, Math.max(0f, reductionPercentPerFighter * livingFighters));
        return SkillEffectSupport.reductionMult(reductionPercent);
    }

    @Override
    public String modifyDamageTaken(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        float reductionPercentPerFighter = FighterListenerEffect.strikecraftValue(fighter, carrier, REDUCTION_PERCENT_PER_FIGHTER_KEY);
        if (PhaseEntangledWingsListener.isApplyingSharedDamage() || reductionPercentPerFighter <= 0f) {
            return null;
        }
        CombatEngineAPI engine = Global.getCombatEngine();
        float mult = damageTakenMult(reductionPercentPerFighter, fightersOutWithWing(fighter, wingMembers.membersOf(fighter, engine), engine));
        if (mult >= 1f) {
            return null;
        }
        damage.getModifier().modifyMult(REDUCTION_MOD_ID, mult);
        return REDUCTION_MOD_ID;
    }

    static int fightersOutWithWing(ShipAPI fighter, List<ShipAPI> members, CombatEngineAPI engine) {
        int count = CombatQueries.isAliveNotHulk(fighter) ? 1 : 0;
        for (int i = 0; i < members.size(); i++) {
            ShipAPI member = members.get(i);
            if (member != fighter && PhaseEntangledWingsListener.isOutWithWing(member, engine)) {
                count++;
            }
        }
        return count;
    }
}
