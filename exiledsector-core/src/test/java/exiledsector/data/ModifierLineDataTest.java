package exiledsector.data;

import exiledsector.ProjectFiles;
import exiledsector.items.modifier.ModifierLine;
import exiledsector.items.modifier.ScaleContext;
import exiledsector.items.modifier.TierGroup;
import exiledsector.items.modifier.TierRange;
import exiledsector.items.modifier.ValueScaling;
import org.json.JSONArray;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModifierLineDataTest {

    private static final String STAR_CHART_MODIFIERS = "data/config/exiledSector/star_chart_modifiers.csv";

    @Test
    void everyStarChartTierGroupRollsEachOfItsValuesEvenly() throws Exception {
        JSONArray rows = ProjectFiles.csvRows(STAR_CHART_MODIFIERS);
        List<String> violations = new ArrayList<>();
        int checkedGroups = 0;
        for (int row = 0; row < rows.length(); row++) {
            for (String entry : rows.getJSONObject(row).getString("lines").split(";")) {
                ModifierLine line = ModifierLine.parse(entry.trim()).line();
                if (!(line.scaling() instanceof ValueScaling.PerTierGroup tierGroups) || !tierGroups.variesWithinAPoint()) {
                    continue;
                }
                for (int group = 0; group < tierGroups.groups().size(); group++) {
                    Map<Float, Integer> counts = valueCounts(line, lowestTier(tierGroups.groups().get(group)));
                    int stepCount = Math.round(tierGroups.highAt(group) - tierGroups.lowAt(group)) + 1;
                    int fewest = counts.values().stream().mapToInt(Integer::intValue).min().orElseThrow();
                    int most = counts.values().stream().mapToInt(Integer::intValue).max().orElseThrow();
                    if (counts.size() != stepCount || most - fewest > 1) {
                        violations.add(entry.trim() + " group " + group + ": " + counts);
                    }
                    checkedGroups++;
                }
            }
        }

        assertTrue(checkedGroups > 20, "checked " + checkedGroups);
        assertEquals(List.of(), violations);
    }

    private static int lowestTier(TierGroup group) {
        int tier = TierRange.LOWEST_TIER;
        while (!group.contains(tier)) {
            tier++;
        }
        return tier;
    }

    private static Map<Float, Integer> valueCounts(ModifierLine line, int tier) {
        Map<Float, Integer> counts = new TreeMap<>();
        for (int position = 0; position <= (int) ModifierLine.TIER_ROLL_POSITIONS; position++) {
            counts.merge(line.valueFor(position, ScaleContext.ofTier(tier)), 1, Integer::sum);
        }
        return counts;
    }
}
