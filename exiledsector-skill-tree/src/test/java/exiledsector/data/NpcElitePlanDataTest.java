package exiledsector.data;

import exiledsector.ModCsv;
import exiledsector.TestCsv;
import exiledsector.i18n.Catalogue;
import exiledsector.i18n.I18n;
import exiledsector.i18n.LocaleChain;
import exiledsector.i18n.RealCatalogue;
import exiledsector.skills.npc.build.NpcCohesionData;
import exiledsector.skills.npc.faction.NpcFactionTech;
import exiledsector.skills.npc.faction.NpcFactionVolumes;
import exiledsector.skills.npc.faction.TestFactionVolumes;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;
import exiledsector.skills.npc.elitefleet.NpcEliteFleets;
import exiledsector.skills.npc.elitefleet.NpcElitePlans;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
import exiledsector.skills.tags.RealThemeTags;
import exiledsector.skills.tags.SkillTags;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static exiledsector.ProjectFiles.csvRows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class NpcElitePlanDataTest {

    private static final Set<String> AUTOMATED_VOLUMES = Set.of("REDACTED", "omega", "domain_drones");
    private static final String LIONS_GUARD = "lions_guard";
    private static final String LIONS_GUARD_NAME = "Lion's Guard";
    private static final String NAME_KEY_PREFIX = NpcEliteFleets.NAME_KEY_PREFIX;
    private static final List<String> SHIPPED_LOCALES = List.of(LocaleChain.ENGLISH, LocaleChain.SIMPLIFIED_CHINESE);
    private static final String WEAPON_DATA_FILE = "weapons/weapon_data.csv";
    private static final String NPC_FACTION_VOLUMES_PATH = "data/config/exiledSector/npc_faction_volumes.csv";
    private static final List<String> WEIGHT_COLUMNS = List.of("factions", "volumes", "weapon_weights", "roles", "weapon_bias", "tree_focus",
            "officer_skills");
    private static final Set<String> OFFICER_COMBAT_SKILLS = Set.of("helmsmanship", "combat_endurance", "impact_mitigation", "damage_control",
            "field_modulation", "point_defense", "target_analysis", "ballistic_mastery", "systems_expertise", "missile_specialization",
            "gunnery_implants", "energy_weapon_mastery", "ordnance_expert", "polarized_armor");

    @BeforeEach
    void loadRealPlans() throws Exception {
        RealThemeTags.load();
        NpcCohesionData.load();
        TestFactionVolumes.load(csvRows(NPC_FACTION_VOLUMES_PATH));
        TestCsv.load(NpcElitePlans.PLAN_COLUMN, NpcElitePlans.DATA_PATH, csvRows(NpcElitePlans.DATA_PATH), NpcElitePlans::load);
    }

    @Test
    void theFactionTableMarksEveryVanillaMarketFactionAndTheMercenariesAsMarketFactions() throws Exception {
        TestCsv.load(NpcFactionTech.FACTION_COLUMN, NpcFactionTech.DATA_PATH, csvRows(NpcFactionTech.DATA_PATH), NpcFactionTech::load);

        List<String> marketFactions = List.of("hegemony", "tritachyon", "persean", "sindrian_diktat", "luddic_church", "luddic_path", "pirates",
                "independent", "mercenary").stream().filter(NpcFactionTech::isMarketFaction).toList();

        assertEquals(9, marketFactions.size(), marketFactions.toString());
        assertFalse(NpcFactionTech.isMarketFaction(LIONS_GUARD));
    }

    @Test
    void everyPlanRowLoadsWithEveryEntryItLists() throws Exception {
        JSONArray rows = csvRows(NpcElitePlans.DATA_PATH);
        List<String> violations = new ArrayList<>();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.getJSONObject(i);
            String planId = ModCsv.text(row, NpcElitePlans.PLAN_COLUMN);
            NpcElitePlan plan = NpcElitePlans.byId(planId);
            if (plan == null) {
                violations.add(planId + " did not load");
                continue;
            }
            List<Map<String, Float>> loadedColumns = List.of(plan.factionWeights(), plan.volumeWeights(), plan.weaponWeights(),
                    plan.roleWeights(), plan.weaponBias(), plan.treeFocus(), plan.officerSkills());
            for (int column = 0; column < WEIGHT_COLUMNS.size(); column++) {
                int listed = CsvRows.entries(ModCsv.text(row, WEIGHT_COLUMNS.get(column))).size();
                if (loadedColumns.get(column).size() != listed) {
                    violations.add(planId + " " + WEIGHT_COLUMNS.get(column) + " lists " + listed + " entries but loaded " + loadedColumns.get(column));
                }
            }
            if (plan.factionWeights().isEmpty()) {
                violations.add(planId + " names no faction");
            }
            String techText = ModCsv.text(row, "tech");
            if (!techText.isEmpty() && plan.techPosition() == null) {
                violations.add(planId + " has the tech '" + techText + "', which is not a number from 0 to 100");
            }
            String splashChanceText = ModCsv.text(row, "splash_chance");
            if (!splashChanceText.isEmpty() && plan.splashChance() == null) {
                violations.add(planId + " has the splash_chance '" + splashChanceText + "', which is not a number from 0 to 1");
            }
            if (VanillaWeaponData.available()) {
                plan.weaponWeights().keySet().stream().filter(weaponId -> !vanillaWeaponIds().contains(weaponId))
                        .forEach(weaponId -> violations.add(planId + " weighs " + weaponId + ", which is not a vanilla weapon"));
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void everyPlanFactionHasAFactionVolumeAndEveryCrewedVolumeHasAPlan() {
        List<String> violations = new ArrayList<>();
        Set<String> volumesWithPlans = new TreeSet<>();
        for (NpcElitePlan plan : NpcElitePlans.all()) {
            volumesWithPlans.addAll(plan.volumeWeights().keySet());
            for (String factionId : plan.factionWeights().keySet()) {
                if (!factionId.equals(NpcElitePlan.ANY_FACTION) && NpcFactionVolumes.volumeFor(factionId) == null) {
                    violations.add(plan.id() + " names " + factionId + ", which has no row in " + NPC_FACTION_VOLUMES_PATH);
                }
            }
            for (String skillId : plan.officerSkills().keySet()) {
                if (!OFFICER_COMBAT_SKILLS.contains(skillId)) {
                    violations.add(plan.id() + " leans on " + skillId + ", which is not a vanilla officer combat skill");
                }
            }
        }
        for (String volume : SkillTags.FACTION_VOLUMES) {
            if (!AUTOMATED_VOLUMES.contains(volume) && !volumesWithPlans.contains(volume)) {
                violations.add("No plan rolls for the " + volume + " volume");
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void everyPlanIsNamedForEveryFactionThatRollsItInEveryShippedLanguage() {
        List<String> violations = new ArrayList<>();
        for (String locale : SHIPPED_LOCALES) {
            Catalogue catalogue = RealCatalogue.of(locale);
            I18n.install(catalogue, catalogue);
            for (NpcElitePlan plan : NpcElitePlans.all()) {
                for (String factionId : factionsRolling(plan)) {
                    String name = NpcEliteFleets.nameFor(factionId, plan.id());
                    if (name == null) {
                        violations.add(locale + ": " + plan.id() + " has no name for " + factionId);
                    } else if (locale.equals(LocaleChain.ENGLISH) && factionId.equals(LIONS_GUARD) && !name.contains(LIONS_GUARD_NAME)) {
                        violations.add(plan.id() + " names Lion's Guard fleets '" + name + "', which vanilla no longer finds as Lion's Guard fleets");
                    }
                }
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void aFactionNameForAPlanIsInEveryShippedLanguageOnceAnyHasIt() {
        List<Catalogue> catalogues = SHIPPED_LOCALES.stream().map(RealCatalogue::of).toList();
        List<String> violations = new ArrayList<>();
        for (NpcElitePlan plan : NpcElitePlans.all()) {
            for (String factionId : factionsRolling(plan)) {
                String factionKey = NAME_KEY_PREFIX + plan.id() + "." + factionId;
                boolean expected = factionId.equals(LIONS_GUARD) || catalogues.stream().anyMatch(catalogue -> catalogue.has(factionKey));
                for (Catalogue catalogue : catalogues) {
                    if (expected && !catalogue.has(factionKey)) {
                        violations.add(catalogue.locale() + ": " + plan.id() + " has no " + factionId + " name (" + factionKey + ")");
                    }
                }
            }
        }
        assertEquals(List.of(), violations);
    }

    private static Set<String> vanillaWeaponIds() {
        try {
            Set<String> weaponIds = new TreeSet<>();
            VanillaWeaponData.csvRows(VanillaWeaponData.GAME_DATA_FOLDER.resolve(WEAPON_DATA_FILE)).forEach(row -> weaponIds.add(row.get("id")));
            return weaponIds;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Set<String> factionsRolling(NpcElitePlan plan) {
        Set<String> factionIds = new TreeSet<>(plan.factionWeights().keySet());
        factionIds.remove(NpcElitePlan.ANY_FACTION);
        for (String volume : plan.volumeWeights().keySet()) {
            factionIds.addAll(NpcFactionVolumes.factionsIn(volume));
        }
        factionIds.add("modded_faction_without_a_name");
        return factionIds;
    }
}
