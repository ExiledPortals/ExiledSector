package exiledsector.charts.effect;

import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.npc.grant.NpcGrantSource;
import exiledsector.skills.NotableEffectScaling;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public final class ChartEliteShips {

    public static final int BOOSTED_NOTABLES = ((NotableEffectScaling) SpecialSkillEffect.CHOSEN_NOTABLES_EFFECT_PERCENT.backing()).notables();
    public static final float NOTABLE_EFFECT_PERCENT = NpcGrantSource.ELITE_NOTABLE_EFFECT_PERCENT;
    public static final float ITEM_QUANTITY_MORE_PERCENT = 50f;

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

    public static float itemQuantityMult(boolean elite) {
        return elite ? 1f + ITEM_QUANTITY_MORE_PERCENT / 100f : 1f;
    }
}
