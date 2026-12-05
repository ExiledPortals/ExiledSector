package exiledsector.charts.effect;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.i18n.StyledText;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.modifiers.ModifierLine;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class ChartEnemyAuras {

    private static final Logger LOG = Logger.getLogger(ChartEnemyAuras.class);

    record Origin(String hullItemId) {
    }

    private ChartEnemyAuras() {
    }

    static boolean available(String hullItemId) {
        return ItemDefinitions.get(hullItemId) != null;
    }

    static Map<String, String> assign(List<FleetMemberAPI> members, Map<String, Integer> shipsByHullItemId, Random random) {
        if (members == null || shipsByHullItemId.isEmpty()) {
            return Map.of();
        }
        List<FleetMemberAPI> candidates = ChartFleetMembers.shuffledCombatShips(members, random);
        candidates.sort(Comparator.comparingInt(ChartEnemyAuras::hullSizeRank).reversed());
        Map<String, String> hullItemIdByMemberId = new LinkedHashMap<>();
        int next = 0;
        for (Map.Entry<String, Integer> aura : shipsByHullItemId.entrySet()) {
            for (int i = 0; i < aura.getValue() && next < candidates.size(); i++) {
                hullItemIdByMemberId.put(candidates.get(next++).getId(), aura.getKey());
            }
        }
        return hullItemIdByMemberId;
    }

    private static int hullSizeRank(FleetMemberAPI member) {
        HullSize hullSize = member.getHullSpec() == null ? null : member.getHullSpec().getHullSize();
        return hullSize == null ? -1 : hullSize.ordinal();
    }

    static List<SkillTypeEffect> effects(String hullItemId, HullSize hullSize) {
        ItemDefinition definition = hullItemId == null ? null : ItemDefinitions.get(hullItemId);
        if (definition == null) {
            return List.of();
        }
        List<SkillTypeEffect> effects = new ArrayList<>();
        for (PoolEntry entry : definition.pool()) {
            for (ModifierLine line : entry.modifier().lines()) {
                SkillEffect effect = effectNamed(hullItemId, line.effectName());
                if (effect != null) {
                    effects.add(new SkillTypeEffect(effect, line.valueFor((line.min() + line.max()) / 2f, hullSize)));
                }
            }
        }
        return effects;
    }

    static List<StyledText> descriptionLines(String hullItemId) {
        List<StyledText> lines = new ArrayList<>();
        for (SkillTypeEffect effect : effects(hullItemId, null)) {
            lines.add(effect.effect().description(effect.magnitude()));
        }
        return lines;
    }

    static String displayName(String hullItemId) {
        ItemDefinition definition = ItemDefinitions.get(hullItemId);
        return definition == null ? hullItemId : definition.displayName();
    }

    private static SkillEffect effectNamed(String hullItemId, String effectName) {
        try {
            return SkillEffect.byName(effectName);
        } catch (IllegalArgumentException e) {
            LOG.warn("[ExiledSector] Skipping the unknown effect " + effectName + " on the enemy aura from " + hullItemId);
            return null;
        }
    }
}
