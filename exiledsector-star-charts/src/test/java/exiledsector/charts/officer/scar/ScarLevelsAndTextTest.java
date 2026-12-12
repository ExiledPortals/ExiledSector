package exiledsector.charts.officer.scar;

import exiledsector.i18n.Style;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScarLevelsAndTextTest {

    @BeforeEach
    void loadScars() throws Exception {
        ScarFixtures.loadShipped();
    }

    @Test
    void eachStackAddsALevelPlusTheRowsExtraLevels() {
        Map<String, ScarRow> rows = Map.of(
                "plain", new ScarRow("plain", null, 0f, List.of(), List.of(), 0),
                "heavy", new ScarRow("heavy", null, 0f, List.of(), List.of(), 3),
                "stacked", new ScarRow("stacked", null, 0f, List.of(), List.of(), 2));
        Map<String, Integer> scars = new LinkedHashMap<>();
        scars.put("plain", 2);
        scars.put("heavy", 1);
        scars.put("stacked", 3);
        assertEquals(2 + 4 + 9, ScarLevels.extraLevels(scars, rows::get));
    }

    @Test
    void unknownScarsStillCountOneLevelPerStack() {
        assertEquals(2, ScarLevels.extraLevels(Map.of("retired_scar", 2), scarId -> null));
        assertEquals(0, ScarLevels.extraLevels(null));
    }

    @Test
    void everyScarHasAName() {
        for (ScarRow row : ScarTable.rows()) {
            assertTrue(Translation.has(ScarText.NAME_KEY_PREFIX + row.id()), row.id());
        }
        assertEquals("retired_scar", ScarText.name("retired_scar"));
    }

    @Test
    void theEpithetUsesTheMostStackedScarAndTheFirstOnTies() {
        Map<String, Integer> scars = new LinkedHashMap<>();
        scars.put("kited", 1);
        scars.put("rammed", 2);
        scars.put("overloaded", 2);
        assertEquals("rammed", ScarText.mostStacked(scars));
        assertEquals("Vera Sollis the Rammed", ScarText.epithet("Vera Sollis", scars));
        assertEquals("Vera Sollis", ScarText.epithet("Vera Sollis", Map.of()));
        assertNull(ScarText.mostStacked(null));
    }

    @Test
    void tooltipLinesNameEachScarWithItsStacksAndFittingEffects() throws Exception {
        ScarFixtures.load(new JSONArray()
                .put(new JSONObject().put("id", "kinetic_scarred")
                        .put("effects", "shields:SCAR_SHIELD_DAMAGE_TAKEN_MULT:-3; no_shields:SCAR_KINETIC_DAMAGE_TAKEN_MULT:-7"))
                .put(new JSONObject().put("id", "humbled").put("extra_levels", "2"))
                .put(new JSONObject().put("id", ScarTable.FALLBACK_SCAR_ID)));
        Map<String, Integer> scars = new LinkedHashMap<>();
        scars.put("kinetic_scarred", 2);
        scars.put("humbled", 1);
        List<StyledText> lines = ScarText.tooltipLines(scars, Map.of("humbled", List.of("faulty_grid")), ScarFixtures.UNSHIELDED_WARSHIP);
        assertEquals(2, lines.size());
        assertTrue(lines.get(0).plain().startsWith("Kinetic-Scarred x2: "), lines.get(0).plain());
        assertEquals("Kinetic-Scarred x2: 13.51% less kinetic damage taken, +2 to flagship level", lines.get(0).plain());
        assertEquals("Humbled: +3 to flagship level, faulty_grid", lines.get(1).plain());
    }

    @Test
    void tooltipLinesShowTheCompoundedTotalOfStackedLessDamageTakenScars() throws Exception {
        ScarFixtures.load(new JSONArray()
                .put(new JSONObject().put("id", "sun_scorched").put("effects", "any:SCAR_ENERGY_DAMAGE_TAKEN_MULT:-12; any:SCAR_ARMOR_PERCENT:8"))
                .put(new JSONObject().put("id", ScarTable.FALLBACK_SCAR_ID)));
        String line = ScarText.tooltipLines(Map.of("sun_scorched", 10), Map.of(), ScarFixtures.UNSHIELDED_WARSHIP).get(0).plain();
        assertEquals("Sun-Scorched x10: 72.15% less energy damage taken, 80% increased armor, +10 to flagship level", line);
    }

    @Test
    void scarEffectsReadAsListItemsWithoutNamingTheShip() {
        HullFacts everyFeature = new HullFacts(true, true, true, true, true, true, true, true, true, true);
        for (ScarRow row : ScarTable.rows()) {
            String line = ScarText.tooltipLines(Map.of(row.id(), 1), Map.of(), everyFeature).get(0).plain();
            assertTrue(!line.replace("strikecraft launched from this ship", "").contains("this ship") &&!line.contains(".,") && !line.contains(", I") && !line.contains(", T"), line);
        }
        StyledText item = ScarText.listItem(StyledText.parse("Strikecraft launched from this ship deal <good>15%</good> increased damage."));
        assertEquals("strikecraft launched from this ship deal <good>15%</good> increased damage", item.toMarkup());
        assertEquals("<good>15%</good> reduced EMP damage taken", ScarText.listItem(StyledText.parse("<good>15%</good> reduced EMP damage taken.")).toMarkup());
    }

    @Test
    void everyScarEffectIsColouredAsBadForThePlayer() {
        for (ScarRow row : ScarTable.rows()) {
            for (ScarRow.Effect effect : row.effects()) {
                StyledText line = ScarText.playerView(effect.effect(), effect.magnitudePerStack());
                String label = row.id() + " " + effect.effect() + ": " + line.toMarkup();
                assertTrue(line.spans().stream().noneMatch(span -> span.style() == Style.GOOD), label);
                assertTrue(line.spans().stream().anyMatch(span -> span.style() == Style.BAD), label);
            }
        }
    }
}
