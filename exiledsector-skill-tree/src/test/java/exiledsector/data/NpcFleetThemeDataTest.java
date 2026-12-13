package exiledsector.data;

import exiledsector.ModCsv;
import exiledsector.TestCsv;
import exiledsector.i18n.Catalogue;
import exiledsector.i18n.I18n;
import exiledsector.i18n.LocaleChain;
import exiledsector.i18n.RealCatalogue;
import exiledsector.skills.npc.build.NpcCohesionData;
import exiledsector.skills.npc.faction.NpcFactionVolumes;
import exiledsector.skills.npc.faction.TestFactionVolumes;
import exiledsector.skills.npc.theme.NpcFleetTheme;
import exiledsector.skills.npc.theme.NpcFleetThemeRoll;
import exiledsector.skills.npc.theme.NpcFleetThemes;
import exiledsector.skills.tags.RealThemeTags;
import exiledsector.skills.tags.SkillTags;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static exiledsector.ProjectFiles.csvRows;
import static org.junit.jupiter.api.Assertions.assertEquals;

class NpcFleetThemeDataTest {

    private static final String LIONS_GUARD = "lions_guard";
    private static final String LIONS_GUARD_NAME = "Lion's Guard";
    private static final String NAME_KEY_PREFIX = "npcTheme.name.";
    private static final List<String> SHIPPED_LOCALES = List.of(LocaleChain.ENGLISH, LocaleChain.SIMPLIFIED_CHINESE);
    private static final String NPC_FACTION_VOLUMES_PATH = "data/config/exiledSector/npc_faction_volumes.csv";
    private static final List<String> WEIGHT_COLUMNS = List.of("factions", "volumes", "fleet_types", "roles", "weapon_bias", "tree_focus",
            "officer_skills");
    private static final Set<String> OFFICER_COMBAT_SKILLS = Set.of("helmsmanship", "combat_endurance", "impact_mitigation", "damage_control",
            "field_modulation", "point_defense", "target_analysis", "ballistic_mastery", "systems_expertise", "missile_specialization",
            "gunnery_implants", "energy_weapon_mastery", "ordnance_expert", "polarized_armor");

    @BeforeEach
    void loadRealThemes() throws Exception {
        RealThemeTags.load();
        NpcCohesionData.load();
        TestFactionVolumes.load(csvRows(NPC_FACTION_VOLUMES_PATH));
        TestCsv.load(NpcFleetThemes.THEME_COLUMN, NpcFleetThemes.DATA_PATH, csvRows(NpcFleetThemes.DATA_PATH), NpcFleetThemes::load);
    }

    @Test
    void everyThemeRowLoadsWithEveryEntryItLists() throws Exception {
        JSONArray rows = csvRows(NpcFleetThemes.DATA_PATH);
        List<String> violations = new ArrayList<>();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.getJSONObject(i);
            String themeId = ModCsv.text(row, NpcFleetThemes.THEME_COLUMN);
            NpcFleetTheme theme = NpcFleetThemes.byId(themeId);
            if (theme == null) {
                violations.add(themeId + " did not load");
                continue;
            }
            List<Map<String, Float>> loadedColumns = List.of(theme.factionWeights(), theme.volumeWeights(), theme.fleetTypeWeights(),
                    theme.roleWeights(), theme.weaponBias(), theme.treeFocus(), theme.officerSkills());
            for (int column = 0; column < WEIGHT_COLUMNS.size(); column++) {
                int listed = CsvRows.entries(ModCsv.text(row, WEIGHT_COLUMNS.get(column))).size();
                if (loadedColumns.get(column).size() != listed) {
                    violations.add(themeId + " " + WEIGHT_COLUMNS.get(column) + " lists " + listed + " entries but loaded " + loadedColumns.get(column));
                }
            }
            if (theme.factionWeights().isEmpty()) {
                violations.add(themeId + " names no faction");
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void everyThemeFactionHasAFactionVolumeAndEveryVolumeHasATheme() {
        List<String> violations = new ArrayList<>();
        Set<String> volumesWithThemes = new TreeSet<>();
        for (NpcFleetTheme theme : NpcFleetThemes.all()) {
            volumesWithThemes.addAll(theme.volumeWeights().keySet());
            for (String factionId : theme.factionWeights().keySet()) {
                if (NpcFactionVolumes.volumeFor(factionId) == null) {
                    violations.add(theme.id() + " names " + factionId + ", which has no row in " + NPC_FACTION_VOLUMES_PATH);
                }
            }
            for (String skillId : theme.officerSkills().keySet()) {
                if (!OFFICER_COMBAT_SKILLS.contains(skillId)) {
                    violations.add(theme.id() + " leans on " + skillId + ", which is not a vanilla officer combat skill");
                }
            }
        }
        for (String volume : SkillTags.FACTION_VOLUMES) {
            if (!volumesWithThemes.contains(volume)) {
                violations.add("No theme rolls for the " + volume + " volume");
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void everyThemeIsNamedForEveryFactionThatRollsItInEveryShippedLanguage() {
        List<String> violations = new ArrayList<>();
        for (String locale : SHIPPED_LOCALES) {
            Catalogue catalogue = RealCatalogue.of(locale);
            I18n.install(catalogue, catalogue);
            for (NpcFleetTheme theme : NpcFleetThemes.all()) {
                for (String factionId : factionsRolling(theme)) {
                    String name = NpcFleetThemeRoll.nameFor(factionId, theme.id());
                    if (name == null) {
                        violations.add(locale + ": " + theme.id() + " has no name for " + factionId);
                    } else if (locale.equals(LocaleChain.ENGLISH) && factionId.equals(LIONS_GUARD) && !name.contains(LIONS_GUARD_NAME)) {
                        violations.add(theme.id() + " names Lion's Guard fleets '" + name + "', which vanilla no longer finds as Lion's Guard fleets");
                    }
                }
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void aFactionNameForAThemeIsInEveryShippedLanguageOnceAnyHasIt() {
        List<Catalogue> catalogues = SHIPPED_LOCALES.stream().map(RealCatalogue::of).toList();
        List<String> violations = new ArrayList<>();
        for (NpcFleetTheme theme : NpcFleetThemes.all()) {
            for (String factionId : factionsRolling(theme)) {
                String factionKey = NAME_KEY_PREFIX + theme.id() + "." + factionId;
                boolean expected = factionId.equals(LIONS_GUARD) || catalogues.stream().anyMatch(catalogue -> catalogue.has(factionKey));
                for (Catalogue catalogue : catalogues) {
                    if (expected && !catalogue.has(factionKey)) {
                        violations.add(catalogue.locale() + ": " + theme.id() + " has no " + factionId + " name (" + factionKey + ")");
                    }
                }
            }
        }
        assertEquals(List.of(), violations);
    }

    private static Set<String> factionsRolling(NpcFleetTheme theme) {
        Set<String> factionIds = new TreeSet<>(theme.factionWeights().keySet());
        for (String volume : theme.volumeWeights().keySet()) {
            factionIds.addAll(NpcFactionVolumes.factionsIn(volume));
        }
        factionIds.add("modded_faction_without_a_name");
        return factionIds;
    }
}
