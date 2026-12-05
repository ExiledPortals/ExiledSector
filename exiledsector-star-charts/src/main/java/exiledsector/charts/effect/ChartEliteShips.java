package exiledsector.charts.effect;

import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.NotableEffectScaling;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public final class ChartEliteShips {

    public static final int BOOSTED_NOTABLES = ((NotableEffectScaling) SpecialSkillEffect.CHOSEN_NOTABLES_EFFECT_PERCENT.backing()).notables();
    public static final float NOTABLE_EFFECT_PERCENT = 100f;
    public static final float ITEM_QUANTITY_MORE_PERCENT = 50f;
    static final String MOD_ID_PREFIX = ChartEnemyShipEffects.MOD_ID_PREFIX + "elite_";

    record Origin() {
    }

    private ChartEliteShips() {
    }

    static Set<String> assign(List<FleetMemberAPI> members, int count, Random random) {
        if (members == null || count <= 0) {
            return Set.of();
        }
        Set<String> eliteMemberIds = new LinkedHashSet<>();
        for (FleetMemberAPI member : ChartFleetMembers.shuffledCombatShips(members, random)) {
            if (eliteMemberIds.size() >= count) {
                break;
            }
            eliteMemberIds.add(member.getId());
        }
        return eliteMemberIds;
    }

    static EffectContribution contribution() {
        return new EffectContribution(new Origin(), MOD_ID_PREFIX,
                List.of(new SkillTypeEffect(SpecialSkillEffect.CHOSEN_NOTABLES_EFFECT_PERCENT, NOTABLE_EFFECT_PERCENT)), null, null, false, false);
    }

    public static float itemQuantityMult(boolean elite) {
        return elite ? 1f + ITEM_QUANTITY_MORE_PERCENT / 100f : 1f;
    }
}
