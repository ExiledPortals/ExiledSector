package exiledsector.data;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.TestCsv;
import exiledsector.effectsource.SkillTreeEffectSource;
import exiledsector.skills.AffinitySteps;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.npc.build.NpcCohesionData;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.scoring.NpcFocus;
import exiledsector.skills.npc.scoring.NpcGoalTier;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.weapon.NpcWeaponAxis;
import exiledsector.skills.npc.scoring.NpcSynergies;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.weapon.NpcJobs;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.skills.tags.SkillTags;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static exiledsector.ProjectFiles.csvRows;
import static org.junit.jupiter.api.Assertions.assertEquals;

class NpcDataTest {

    private static final String NPC_FACTION_VOLUMES_PATH = "data/config/exiledSector/npc_faction_volumes.csv";
    private static final String TREE_FLEET_FACTIONS_PATH = "data/config/exiledSector/tree_fleet_factions.csv";
    private static final Map<String, String> FOCUS_ID_COLUMN_BY_PATH = Map.of(
            "data/config/exiledSector/npc_faction_focus.csv", "faction",
            "data/config/exiledSector/npc_ship_system_focus.csv", "system");
    private static final Set<String> OFFICER_INTENTS = Set.of("expand", "push", "challenge", "defend", "hold");
    private static final Set<String> NEVER_TAKEN = Set.of("ludds_light", "at_any_cost");
    private static final String LONG_RANGE = "long_range";
    private static final String BALLISTIC_RANGEFINDER = "ballistic_rangefinder";
    private static final String DEFENSIVE_TARGETING_ARRAY = "defensive_targeting_array";
    private static final String CARRIER_ROLE = "carrier";
    private static final String AI_SUBSYSTEM = "ai_subsystem";
    private static final String AFFINITY_TYPE = "affinity";
    private static final Set<SkillEffect> AFFINITIES = Set.of(SpecialSkillEffect.LOW_TECH_AFFINITY_FLAT, SpecialSkillEffect.MIDLINE_AFFINITY_FLAT,
            SpecialSkillEffect.HIGH_TECH_AFFINITY_FLAT);
    private static final Map<String, SkillEffect> AFFINITY_BY_ROOT = Map.of(
            "root_low_tech", SpecialSkillEffect.LOW_TECH_AFFINITY_FLAT,
            "root_midline", SpecialSkillEffect.MIDLINE_AFFINITY_FLAT,
            "root_high_tech", SpecialSkillEffect.HIGH_TECH_AFFINITY_FLAT);
    private static final List<HullSize> HULL_SIZES = List.of(HullSize.FRIGATE, HullSize.DESTROYER, HullSize.CRUISER, HullSize.CAPITAL_SHIP);

    @BeforeAll
    static void loadTreeAndCohesionTables() throws Exception {
        RealSkillData.load();
        NpcCohesionData.load();
    }

    private static long entryCount(String listText) {
        return CsvRows.entries(listText).size();
    }

    @Test
    void everyNpcFactionVolumeRowNamesAVanillaFactionVolume() throws Exception {
        JSONArray rows = csvRows(NPC_FACTION_VOLUMES_PATH);
        List<String> violations = new ArrayList<>();
        if (rows.length() == 0) {
            violations.add(NPC_FACTION_VOLUMES_PATH + " has no rows");
        }
        for (int index = 0; index < rows.length(); index++) {
            JSONObject row = rows.getJSONObject(index);
            String faction = row.optString("faction").trim();
            String volume = row.optString("volume").trim();
            if (!faction.isEmpty() && !SkillTags.FACTION_VOLUMES.contains(volume)) {
                violations.add(faction + " -> " + volume);
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void everyTreeFleetFactionRowNamesAVolumeOrTheAiSubsystems() throws Exception {
        JSONArray rows = csvRows(TREE_FLEET_FACTIONS_PATH);
        List<String> violations = new ArrayList<>();
        if (rows.length() == 0) {
            violations.add(TREE_FLEET_FACTIONS_PATH + " has no rows");
        }
        for (int index = 0; index < rows.length(); index++) {
            JSONObject row = rows.getJSONObject(index);
            String faction = row.optString("faction").trim();
            String volume = row.optString("volume").trim();
            boolean home = SkillTags.AI_SUBSYSTEM_INTEGRATION.equals(volume) || SkillTags.isVolume(volume) && !SkillTags.CORE_VOLUME.equals(volume);
            if (!faction.isEmpty() && !home) {
                violations.add(faction + " -> " + volume);
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void everyNpcFocusEntryIsAThemeOrNpcTagWithAPositiveWeight() throws Exception {
        List<String> violations = new ArrayList<>();
        for (Map.Entry<String, String> focusFile : new TreeMap<>(FOCUS_ID_COLUMN_BY_PATH).entrySet()) {
            JSONArray rows = csvRows(focusFile.getKey());
            if (rows.length() == 0) {
                violations.add(focusFile.getKey() + " has no rows");
            }
            for (int index = 0; index < rows.length(); index++) {
                String id = rows.getJSONObject(index).optString(focusFile.getValue(), "");
                for (CsvRows.WeightedEntry entry : CsvRows.weightedEntries(rows.getJSONObject(index).optString("focus", ""), Float.NaN)) {
                    if (!NpcFocus.isFocusTag(entry.key()) || Float.isNaN(entry.weight()) || entry.weight() <= 0f) {
                        violations.add(focusFile.getKey() + " " + id + ": " + entry.text());
                    }
                }
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void everyNpcNodeTagRowNamesARealTypeAndOnlyVocabularyTags() throws Exception {
        JSONArray rows = NpcCohesionData.rows(NpcNodeTags.DATA_PATH);
        List<String> violations = new ArrayList<>();
        for (int index = 0; index < rows.length(); index++) {
            JSONObject row = rows.getJSONObject(index);
            String typeId = row.optString("type", "");
            String tagsText = row.optString("tags", "");
            if (SkillTree.getType(typeId) == null) {
                violations.add(typeId + ": no such skill type");
            }
            if (NpcNodeTags.parseTags(new CsvRows(NpcNodeTags.DATA_PATH), typeId, tagsText).size() != entryCount(tagsText)) {
                violations.add(typeId + ": invalid tags '" + tagsText + "'");
            }
            for (String axisId : NpcNodeTags.requiredAxisIds(SkillTree.getType(typeId))) {
                if (NpcWeaponAxis.byId(axisId) == null) {
                    violations.add(typeId + ": requires unknown weapon axis '" + axisId + "'");
                }
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void everyPowerValueIsOnTheScaleAndRatesANotableOrKeystone() throws Exception {
        JSONArray rows = NpcCohesionData.rows(NpcNodeTags.DATA_PATH);
        List<String> violations = new ArrayList<>();
        for (int index = 0; index < rows.length(); index++) {
            JSONObject row = rows.getJSONObject(index);
            String typeId = row.optString("type", "");
            String powerText = row.optString("power", "").trim();
            if (powerText.isEmpty()) {
                continue;
            }
            if (NpcNodeTags.parsePower(new CsvRows(NpcNodeTags.DATA_PATH), typeId, powerText) == null) {
                violations.add(typeId + ": power '" + powerText + "' is not one of " + NpcNodeTags.POWER_SCALE);
            }
            SkillType type = SkillTree.getType(typeId);
            if (type != null && !NpcGoalTier.isGoal(type.getTier())) {
                violations.add(typeId + ": power on a " + type.getTier() + " node");
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void everyNotableAndKeystoneHasAPowerRow() throws Exception {
        JSONArray rows = NpcCohesionData.rows(NpcNodeTags.DATA_PATH);
        Set<String> ratedTypeIds = new HashSet<>();
        for (int index = 0; index < rows.length(); index++) {
            JSONObject row = rows.getJSONObject(index);
            if (!row.optString("power", "").trim().isEmpty()) {
                ratedTypeIds.add(row.optString("type", ""));
            }
        }
        List<String> unrated = new TreeMap<>(SkillTree.getAllTypes()).values().stream()
                .filter(type -> NpcGoalTier.isGoal(type.getTier()) && !ratedTypeIds.contains(type.getId()))
                .map(SkillType::getId)
                .toList();
        assertEquals(List.of(), unrated);
    }

    private static boolean cutsWeaponRange(SkillType type) {
        for (HullSize hullSize : HULL_SIZES) {
            for (SkillTypeEffect effect : type.effectsFor(hullSize)) {
                String effectName = effect.effect().name();
                if (effectName.contains("WEAPON_RANGE") && !effectName.contains("THRESHOLD") && !effectName.startsWith("FIGHTER")
                        && effect.magnitude() < 0f) {
                    return true;
                }
            }
        }
        return false;
    }

    @Test
    void everyNodeThatCutsWeaponRangeWorksAgainstLongRange() {
        List<String> violations = new TreeMap<>(SkillTree.getAllTypes()).values().stream()
                .filter(type -> cutsWeaponRange(type) && !type.getTags().contains(AI_SUBSYSTEM)
                        && NpcNodeTags.of(type).getOrDefault(LONG_RANGE, 0f) >= 0f)
                .map(type -> type.getId() + " cuts weapon range without a negative " + LONG_RANGE + " NPC tag")
                .toList();
        assertEquals(List.of(), violations);
    }

    @Test
    void luddsLightAndAtAnyCostAreNeverTakenByNpcs() {
        List<String> violations = NEVER_TAKEN.stream().sorted().filter(typeId -> !NpcNodeTags.neverTaken(SkillTree.getType(typeId)))
                .map(typeId -> typeId + " can be taken by NPCs").toList();
        assertEquals(List.of(), violations);
    }

    @Test
    void defensiveTargetingArrayIsOnlyForCarriersWhoseWingsAreMostlyBombers() {
        SkillType defensiveTargetingArray = SkillTree.getType(DEFENSIVE_TARGETING_ARRAY);
        ShipProfile carrier = ShipProfileFixture.of(HullSize.CAPITAL_SHIP, ShieldType.FRONT).fighterBays(6).build();
        NpcWeaponShare bomberWings = new NpcWeaponShare(Map.of(), 0f, Map.of(), 1f, 0f);
        NpcWeaponShare mixedWings = new NpcWeaponShare(Map.of(), 0f, Map.of(), 0.5f, 0f);
        NpcWeaponShare escortWings = new NpcWeaponShare(Map.of(), 0f, Map.of(), 0f, 1f);

        assertEquals(List.of(false, false, true, true, false, false), List.of(
                NpcNodeTags.neverTakenBy(defensiveTargetingArray, carrier, bomberWings),
                NpcNodeTags.takenFirstBy(defensiveTargetingArray, carrier, bomberWings),
                NpcNodeTags.neverTakenBy(defensiveTargetingArray, carrier, mixedWings),
                NpcNodeTags.neverTakenBy(defensiveTargetingArray, carrier, escortWings),
                NpcNodeTags.takenFirstBy(defensiveTargetingArray, carrier, escortWings),
                NpcRoles.byId(CARRIER_ROLE).isPayoff(DEFENSIVE_TARGETING_ARRAY)));
    }

    @Test
    void ballisticRangefinderIsOnlyForShipsWithALargeBallisticSlot() {
        SkillType ballisticRangefinder = SkillTree.getType(BALLISTIC_RANGEFINDER);
        ShipProfile largeSlot = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).largeBallisticSlot(true).build();
        ShipProfile mediumSlots = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).build();

        assertEquals(List.of(false, true), List.of(NpcNodeTags.neverTakenBy(ballisticRangefinder, largeSlot, NpcWeaponShare.NONE),
                NpcNodeTags.neverTakenBy(ballisticRangefinder, mediumSlots, NpcWeaponShare.NONE)));
    }

    @Test
    void everySynergyNamesRealTypes() throws Exception {
        JSONArray rows = NpcCohesionData.rows(NpcSynergies.DATA_PATH);
        List<String> violations = new ArrayList<>();
        for (int index = 0; index < rows.length(); index++) {
            JSONObject row = rows.getJSONObject(index);
            for (String column : List.of("from", "to")) {
                String typeId = row.optString(column).trim();
                if (SkillTree.getType(typeId) == null) {
                    violations.add(column + " " + typeId);
                }
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void everyRoleParsesFullyAndNamesRealPayoffsComplementsIntentsAndJob() throws Exception {
        TestCsv.load(NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, csvRows(NpcJobs.DATA_PATH), NpcJobs::load);
        JSONArray rows = NpcCohesionData.rows(NpcRoles.DATA_PATH);
        List<String> violations = new ArrayList<>();
        if (rows.length() != NpcRoles.all().size()) {
            violations.add(rows.length() + " role rows load as " + NpcRoles.all().size() + " roles");
        }
        for (int index = 0; index < rows.length(); index++) {
            JSONObject row = rows.getJSONObject(index);
            String roleId = row.optString("role", "");
            NpcRole role = NpcRoles.byId(roleId);
            if (role == null) {
                violations.add(roleId + ": doesn't load");
                continue;
            }
            if (role.focus().size() != entryCount(row.optString("focus", ""))) {
                violations.add(roleId + ": invalid focus");
            }
            if (role.fit().size() != entryCount(row.optString("fit", "")) || role.fit().isEmpty()) {
                violations.add(roleId + ": invalid or empty fit");
            }
            role.payoffTypeIds().stream().filter(typeId -> SkillTree.getType(typeId) == null).forEach(typeId -> violations.add(roleId + ": payoff " + typeId));
            role.complementRoleIds().stream().filter(complement -> NpcRoles.byId(complement) == null)
                    .forEach(complement -> violations.add(roleId + ": complement " + complement));
            role.officerIntents().stream().filter(intent -> !OFFICER_INTENTS.contains(intent)).forEach(intent -> violations.add(roleId + ": intent " + intent));
            if (!NpcJobs.isJob(role.jobId())) {
                violations.add(roleId + ": job " + role.jobId());
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void theAffinityNodeOffersEachAffinityOnceWithOneEffect() {
        List<String> violations = new ArrayList<>();
        Set<SkillEffect> offered = new HashSet<>();
        for (String optionId : SkillTree.getType(AFFINITY_TYPE).getChoiceOptionIds()) {
            List<SkillTypeEffect> effects = SkillTree.getType(optionId).getEffects();
            if (effects.size() != 1 || !AffinitySteps.isAffinity(effects.get(0).effect()) || !offered.add(effects.get(0).effect())) {
                violations.add(optionId + " has effects " + effects);
            }
        }
        if (!offered.equals(AFFINITIES)) {
            violations.add(AFFINITY_TYPE + " offers " + offered);
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void aShipWithOnlyItsRootHasOnlyThatRootsAffinity() {
        List<String> violations = new ArrayList<>();
        new TreeMap<>(AFFINITY_BY_ROOT).forEach((rootTypeId, affinity) -> {
            SkillNode root = SkillTree.topology().sortedById().stream()
                    .filter(node -> node.getType().getTier() == SkillTier.ROOT && node.getType().getId().equals(rootTypeId)).findFirst().orElse(null);
            ShipSkillData data = new ShipSkillData();
            if (root == null || !StartingRoots.choose(data, root)) {
                violations.add(rootTypeId + " can't be chosen as a starting root");
                return;
            }
            Map<SkillEffect, Float> totals = AffinitySteps.totals(SkillTreeEffectSource.contributions(data, HullSize.CRUISER));
            if (!totals.keySet().equals(Set.of(affinity)) || totals.get(affinity) <= 0f) {
                violations.add(rootTypeId + " gives " + totals);
            }
        });
        assertEquals(List.of(), violations);
    }
}
