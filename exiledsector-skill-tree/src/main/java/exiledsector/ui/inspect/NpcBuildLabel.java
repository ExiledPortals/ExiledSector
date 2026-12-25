package exiledsector.ui.inspect;

import exiledsector.i18n.Translation;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.tags.ThemeTags;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class NpcBuildLabel {

    static final int THEMES_SHOWN = 2;
    static final String ROLE_KEY_PREFIX = "npcRole.";

    private NpcBuildLabel() {
    }

    static String name(String roleId, List<String> themes) {
        String roleName = roleName(roleId);
        return roleName != null ? roleName : name(themes);
    }

    static String roleName(String roleId) {
        String roleKey = roleId == null ? null : ROLE_KEY_PREFIX + roleId;
        return roleKey != null && Translation.has(roleKey) ? Translation.text(roleKey) : null;
    }

    static String name(List<String> themes) {
        List<String> themeNames = new ArrayList<>();
        for (String theme : themes) {
            themeNames.add(ThemeTags.displayName(theme));
        }
        return String.join(" / ", themeNames);
    }

    static List<String> mainThemes(ShipSkillData skillData) {
        return ranked(themeCounts(skillData), THEMES_SHOWN);
    }

    static Map<String, Integer> themeCounts(ShipSkillData skillData) {
        Map<String, Integer> themeCounts = new HashMap<>();
        if (skillData == null) {
            return themeCounts;
        }
        for (String nodeId : skillData.getAllocatedNodeIds()) {
            SkillNode node = SkillTree.get(nodeId);
            SkillType effectiveType = node == null ? null : node.resolveEffectiveType(skillData);
            if (effectiveType == null || effectiveType.isChoice() || effectiveType.getTier() == SkillTier.ROOT) {
                continue;
            }
            for (String tag : effectiveType.getTags()) {
                if (ThemeTags.isThemeTag(tag)) {
                    themeCounts.merge(tag, 1, Integer::sum);
                }
            }
        }
        return themeCounts;
    }

    static <N extends Number> List<String> ranked(Map<String, N> weightByTheme, int shown) {
        List<String> themeOrder = ThemeTags.ids();
        List<String> rankedThemes = new ArrayList<>(weightByTheme.keySet());
        rankedThemes.sort((a, b) -> {
            int byWeight = Double.compare(weightByTheme.get(b).doubleValue(), weightByTheme.get(a).doubleValue());
            return byWeight != 0 ? byWeight : Integer.compare(themeOrder.indexOf(a), themeOrder.indexOf(b));
        });
        return List.copyOf(rankedThemes.subList(0, Math.min(shown, rankedThemes.size())));
    }
}
