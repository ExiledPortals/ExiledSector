package exiledsector.ui.inspect;

import exiledsector.i18n.Translation;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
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
        String roleKey = roleId == null ? null : ROLE_KEY_PREFIX + roleId;
        if (roleKey != null && Translation.has(roleKey)) {
            return Translation.text(roleKey);
        }
        return name(themes);
    }

    static String name(List<String> themes) {
        List<String> themeNames = new ArrayList<>();
        for (String theme : themes) {
            themeNames.add(ThemeTags.displayName(theme));
        }
        return String.join(" / ", themeNames);
    }

    static List<String> mainThemes(ShipSkillData skillData) {
        if (skillData == null) {
            return List.of();
        }
        Map<String, Integer> themeCounts = new HashMap<>();
        for (String nodeId : skillData.getAllocatedNodeIds()) {
            SkillNode node = SkillTree.get(nodeId);
            if (node == null || node.getType().isChoice() || node.getType().getTier() == SkillTier.ROOT) {
                continue;
            }
            for (String tag : node.getType().getTags()) {
                if (ThemeTags.isThemeTag(tag)) {
                    themeCounts.merge(tag, 1, Integer::sum);
                }
            }
        }
        List<String> themeOrder = ThemeTags.ids();
        List<String> rankedThemes = new ArrayList<>(themeCounts.keySet());
        rankedThemes.sort((a, b) -> themeCounts.get(a).equals(themeCounts.get(b))
                ? Integer.compare(themeOrder.indexOf(a), themeOrder.indexOf(b))
                : Integer.compare(themeCounts.get(b), themeCounts.get(a)));
        return List.copyOf(rankedThemes.subList(0, Math.min(THEMES_SHOWN, rankedThemes.size())));
    }
}
