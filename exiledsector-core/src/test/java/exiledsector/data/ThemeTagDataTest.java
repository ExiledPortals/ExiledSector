package exiledsector.data;

import exiledsector.skills.tags.RealThemeTags;
import exiledsector.skills.tags.ThemeTagScope;
import exiledsector.skills.tags.ThemeTags;
import exiledsector.skills.tags.ThemeTagsExtension;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static java.util.Map.entry;
import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(ThemeTagsExtension.class)
class ThemeTagDataTest {

    private static final Map<String, List<String>> DESIGNED_ANCESTRY = Map.ofEntries(
            entry("kinetic", List.of("kinetic", "damage_type")),
            entry("high_explosive", List.of("high_explosive", "damage_type")),
            entry("fragmentation", List.of("fragmentation", "damage_type")),
            entry("energy_damage", List.of("energy_damage", "damage_type")),
            entry("emp", List.of("emp", "damage_type")),
            entry("beam", List.of("beam", "energy", "weapon")),
            entry("non_beam_energy", List.of("non_beam_energy", "energy", "weapon")),
            entry("low_tech", List.of("low_tech", "affinity")),
            entry("midline", List.of("midline", "affinity")),
            entry("high_tech", List.of("high_tech", "affinity")),
            entry("sensors", List.of("sensors", "logistics")),
            entry("fleet_support", List.of("fleet_support", "fleet")),
            entry("electronic_warfare", List.of("electronic_warfare", "fleet")),
            entry("strikecraft", List.of("strikecraft")));
    private static final Map<String, Set<ThemeTagScope>> DESIGNED_SCOPES = Map.of(
            "weapon", Set.of(ThemeTagScope.SHIP, ThemeTagScope.STAR_CHART),
            "cargo", Set.of(ThemeTagScope.SHIP),
            "salvage", Set.of(ThemeTagScope.SHIP),
            "enemy", Set.of(ThemeTagScope.STAR_CHART),
            "boss", Set.of(ThemeTagScope.STAR_CHART));

    @Test
    void everyThemeTagRowLoadsWithItsParent() throws Exception {
        JSONArray rows = RealThemeTags.rows();
        List<String> violations = new ArrayList<>();
        for (int index = 0; index < rows.length(); index++) {
            JSONObject row = rows.getJSONObject(index);
            String tag = row.optString("tag").trim();
            String parent = row.optString("parent").trim();
            String loadedParent = ThemeTags.parent(tag);
            if (!ThemeTags.isThemeTag(tag)) {
                violations.add("row " + (index + 1) + " (" + tag + ") is skipped at load");
            } else if (!parent.equals(loadedParent == null ? "" : loadedParent)) {
                violations.add(tag + " loses its parent " + parent);
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void theTagsTheCodeNamesSitWhereTheyAreDesigned() {
        List<String> violations = new ArrayList<>();
        DESIGNED_ANCESTRY.forEach((tag, ancestry) -> {
            if (!ancestry.equals(ThemeTags.withAncestors(tag))) {
                violations.add(tag + " has ancestry " + ThemeTags.withAncestors(tag) + ", designed " + ancestry);
            }
        });
        DESIGNED_SCOPES.forEach((tag, scopes) -> {
            if (!scopes.equals(ThemeTags.scopes(tag))) {
                violations.add(tag + " has scopes " + ThemeTags.scopes(tag) + ", designed " + scopes);
            }
        });

        assertEquals(List.of(), violations);
    }
}
