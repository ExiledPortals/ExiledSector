package exiledsector.data;

import exiledsector.ModCsv;
import exiledsector.TestCsv;
import exiledsector.i18n.Catalogue;
import exiledsector.i18n.I18n;
import exiledsector.i18n.LocaleChain;
import exiledsector.i18n.RealCatalogue;
import exiledsector.skills.npc.build.NpcCohesionData;
import exiledsector.skills.npc.faction.NpcFactionTech;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;
import exiledsector.skills.npc.elitefleet.NpcEliteFleets;
import exiledsector.skills.npc.elitefleet.NpcElitePlans;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
import exiledsector.skills.tags.RealThemeTags;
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
import java.util.stream.Stream;

import static exiledsector.ProjectFiles.csvRows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcElitePlanDataTest {

    private static final List<String> MARKET_FACTIONS = List.of("hegemony", "tritachyon", "persean", "sindrian_diktat", "luddic_church", "luddic_path",
            "pirates", "independent", "mercenary");
    private static final String MODDED_FACTION = "modded_faction_without_a_name";
    private static final String LIONS_GUARD = "lions_guard";
    private static final String LIONS_GUARD_NAME = "Lion's Guard";
    private static final String NAME_KEY_PREFIX = NpcEliteFleets.NAME_KEY_PREFIX;
    private static final List<String> SHIPPED_LOCALES = List.of(LocaleChain.ENGLISH, LocaleChain.SIMPLIFIED_CHINESE);
    private static final String WEAPON_DATA_FILE = "weapons/weapon_data.csv";

    private static final List<String> WEIGHT_COLUMNS = List.of("weapon_weights", "roles", "weapon_bias", "tree_focus", "officer_skills");
    private static final Set<String> OFFICER_COMBAT_SKILLS = Set.of("helmsmanship", "combat_endurance", "impact_mitigation", "damage_control",
            "field_modulation", "point_defense", "target_analysis", "ballistic_mastery", "systems_expertise", "missile_specialization",
            "gunnery_implants", "energy_weapon_mastery", "ordnance_expert", "polarized_armor");

    @BeforeEach
    void loadRealPlans() throws Exception {
        RealThemeTags.load();
        NpcCohesionData.load();

        TestCsv.load(NpcElitePlans.PLAN_COLUMN, NpcElitePlans.DATA_PATH, csvRows(NpcElitePlans.DATA_PATH), NpcElitePlans::load);
    }

    @Test
    void theFactionTableMarksEveryVanillaMarketFactionTheMercenariesAndTheLionsGuardAsMarketFactions() throws Exception {
        TestCsv.load(NpcFactionTech.FACTION_COLUMN, NpcFactionTech.DATA_PATH, csvRows(NpcFactionTech.DATA_PATH), NpcFactionTech::load);

        assertEquals(MARKET_FACTIONS, MARKET_FACTIONS.stream().filter(NpcFactionTech::isMarketFaction).toList());
        assertTrue(NpcFactionTech.isMarketFaction(LIONS_GUARD));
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
            List<Map<String, Float>> loadedColumns = List.of(plan.weaponWeights(), plan.roleWeights(), plan.weaponBias(), plan.treeFocus(),
                    plan.officerSkills());
            for (int column = 0; column < WEIGHT_COLUMNS.size(); column++) {
                int listed = CsvRows.entries(ModCsv.text(row, WEIGHT_COLUMNS.get(column))).size();
                if (loadedColumns.get(column).size() != listed) {
                    violations.add(planId + " " + WEIGHT_COLUMNS.get(column) + " lists " + listed + " entries but loaded " + loadedColumns.get(column));
                }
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
    void everyPlanLeansOnVanillaOfficerCombatSkills() {
        List<String> violations = new ArrayList<>();
        for (NpcElitePlan plan : NpcElitePlans.all()) {
            for (String skillId : plan.officerSkills().keySet()) {
                if (!OFFICER_COMBAT_SKILLS.contains(skillId)) {
                    violations.add(plan.id() + " leans on " + skillId + ", which is not a vanilla officer combat skill");
                }
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyPlanIsNamedForEveryFactionButTheLionsGuardInEveryShippedLanguage() {
        List<String> violations = new ArrayList<>();
        for (String locale : SHIPPED_LOCALES) {
            Catalogue catalogue = RealCatalogue.of(locale);
            I18n.install(catalogue, catalogue);
            for (NpcElitePlan plan : NpcElitePlans.all()) {
                Stream.concat(MARKET_FACTIONS.stream(), Stream.of(MODDED_FACTION)).filter(factionId -> NpcEliteFleets.nameFor(factionId, plan.id()) == null)
                        .forEach(factionId -> violations.add(locale + ": " + plan.id() + " has no name for " + factionId));
                String lionsGuardName = NpcEliteFleets.nameFor(LIONS_GUARD, plan.id());
                if (locale.equals(LocaleChain.ENGLISH) && lionsGuardName != null && !lionsGuardName.contains(LIONS_GUARD_NAME)) {
                    violations.add(plan.id() + " names Lion's Guard fleets '" + lionsGuardName + "', which vanilla no longer finds as Lion's Guard fleets");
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
            for (String factionId : Stream.concat(MARKET_FACTIONS.stream(), Stream.of(LIONS_GUARD)).toList()) {
                String factionKey = NAME_KEY_PREFIX + plan.id() + "." + factionId;
                boolean expected = catalogues.stream().anyMatch(catalogue -> catalogue.has(factionKey));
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
}
