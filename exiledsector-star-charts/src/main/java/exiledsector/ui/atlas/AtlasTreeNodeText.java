package exiledsector.ui.atlas;

import exiledsector.charts.atlas.AtlasEffects;
import exiledsector.charts.atlas.AtlasPoints;
import exiledsector.charts.atlas.AtlasState;
import exiledsector.charts.atlas.AtlasModifier;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.tree.AtlasTreeType;
import exiledsector.i18n.Style;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.modifier.Luck;
import exiledsector.skills.SkillTier;

import java.util.ArrayList;
import java.util.List;

public final class AtlasTreeNodeText {

    static final String LINE_KEY_PREFIX = "atlasTree.line.";

    private AtlasTreeNodeText() {
    }

    public static List<StyledText> tooltipBody(AtlasTreeType type, int luckyRolls) {
        return body(type, type.tier() == SkillTier.ROOT ? pointsSourceLine() : null, luckyRolls);
    }

    public static List<StyledText> tooltipBody(AtlasTreeType type, int luckyRolls, AtlasState state) {
        if (type.tier() != SkillTier.ROOT) {
            return body(type, null, luckyRolls);
        }
        StyledText heldLine = heldPointsLine(state);
        int releaseTier = AtlasPoints.releaseTier(state);
        StyledText sourceLine = heldLine != null || releaseTier == AtlasPoints.NO_RELEASE_TIER ? pointsSourceLine()
                : Translation.msg("atlasTree.pointsSourceCapped").arg("cap", AtlasPoints.cap(state)).arg("tier", releaseTier).styled();
        List<StyledText> lines = body(type, sourceLine, luckyRolls);
        if (heldLine != null) {
            lines.add(heldLine);
        }
        return lines;
    }

    private static StyledText pointsSourceLine() {
        return Translation.msg("atlasTree.pointsSource").arg("max", AtlasState.MAX_ATLAS_SKILL_POINTS).styled();
    }

    static StyledText heldPointsLine(AtlasState state) {
        int held = AtlasPoints.held(state);
        int releaseTier = AtlasPoints.releaseTier(state);
        if (held <= 0 || releaseTier == AtlasPoints.NO_RELEASE_TIER) {
            return null;
        }
        return Translation.msg("atlasTree.pointsHeld").count(held).arg("tier", releaseTier).styled();
    }

    static List<StyledText> body(AtlasTreeType type, StyledText extraLine, int luckyRolls) {
        List<StyledText> lines = new ArrayList<>();
        for (ChartGenContext.AppliedEffect effect : type.effects()) {
            addChartLine(lines, effect.effect(), effect.value(), luckyRolls);
        }
        for (AtlasEffects.Line effect : type.atlasEffects()) {
            addLine(lines, atlasLine(effect.effect(), effect.value()));
        }
        String flavour = type.flavourText();
        if (flavour != null && !flavour.isBlank()) {
            lines.add(StyledText.styled(flavour, Style.MUTED));
        }
        if (extraLine != null) {
            lines.add(extraLine);
        }
        return lines;
    }

    static StyledText chartLine(ChartModifier effect, float value) {
        String treeKey = LINE_KEY_PREFIX + effect.name();
        return effect.description(Translation.hasMessage(effect.messageKey(treeKey, value)) ? treeKey : effect.key(), value);
    }

    static void addChartLine(List<StyledText> lines, ChartModifier effect, float value, int luckyRolls) {
        StyledText line = chartLine(effect, value);
        if (line == null || line.isEmpty()) {
            return;
        }
        lines.add(line);
        if (effect.makesLucky()) {
            lines.add(luckyReminder(luckyRolls));
        }
    }

    public static StyledText luckyReminder(int luckyRolls) {
        return luckyRolls <= Luck.BASE_ROLLS ? Translation.msg("chart.lucky.reminder.twice").styled()
                : Translation.msg("chart.lucky.reminder").arg("value", luckyRolls).styled();
    }

    /*
     * @sps atlas-tree-text.atlas-line
     * @what Format an Atlas modifier for display on a tree node or in the effects panel.
     * @params effect - Modifier that selects the message key and number formatting.
     * @params value - Modifier magnitude, rounded to an integer for counted effects.
     * @sideEffects Translation can cache the template and log a missing key once per catalogue.
     * @returns Styled text using the tree-specific translation when available, otherwise the modifier's default key.
     */
    static StyledText atlasLine(AtlasModifier effect, float value) {
        String treeKey = LINE_KEY_PREFIX + effect.name();
        return effect.description(Translation.hasMessage(treeKey) ? treeKey : effect.key(), value);
    }

    private static void addLine(List<StyledText> lines, StyledText line) {
        if (line != null) {
            lines.add(line);
        }
    }
}
