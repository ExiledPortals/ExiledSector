package exiledsector.charts.loot;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.impl.campaign.procgen.DropGroupRow;
import exiledsector.TestCsv;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public final class TestChartLoot {

    private TestChartLoot() {
    }

    public static void use(JSONArray rows) {
        use(rows, groupsIn(rows));
    }

    public static void use(JSONArray rows, Collection<String> loadedGroups) {
        try (TestGame game = TestGame.open()) {
            use(game.settings(), rows, loadedGroups);
        }
    }

    public static void use(SettingsAPI settings, JSONArray rows) {
        use(settings, rows, groupsIn(rows));
    }

    public static void use(SettingsAPI settings, JSONArray rows, Collection<String> loadedGroups) {
        List<DropGroupRow> groupRows = new ArrayList<>();
        for (String group : loadedGroups) {
            DropGroupRow groupRow = mock(DropGroupRow.class);
            when(groupRow.getGroup()).thenReturn(group);
            groupRows.add(groupRow);
        }
        when(settings.getAllSpecs(DropGroupRow.class)).thenReturn(groupRows);
        TestCsv.serve(settings, ChartLoot.ID_COLUMN, ChartLoot.PATH, rows);
        ChartLoot.load();
    }

    private static Set<String> groupsIn(JSONArray rows) {
        Set<String> groups = new LinkedHashSet<>();
        for (int i = 0; i < rows.length(); i++) {
            String group = rows.optJSONObject(i) == null ? "" : rows.optJSONObject(i).optString("group", "").trim();
            if (!group.isEmpty()) {
                groups.add(group);
            }
        }
        return groups;
    }
}
