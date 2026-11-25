package exiledsector.skills.npc;

import exiledsector.skills.AllocatedNode;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.npc.NpcArchetypes.Archetype;
import exiledsector.skills.tags.SkillTags;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcCohesionDataTest {

    private static final Set<String> OFFICER_INTENTS = Set.of("expand", "push", "challenge", "defend", "hold");
    private static final Set<String> NEVER_TAKEN = Set.of("ludds_light", "at_any_cost");
    private static final String LONG_RANGE = "long_range";
    private static final String STATION_SUBSYSTEM = "station_subsystem";
    private static final String UNIFIED_TARGETING_CORE = "unified_targeting_core";
    private static final Set<String> FIGHTER_CARRIERS = Set.of("cruiser_carrier", "capital_carrier", "capital_battlecarrier");
    private static final List<String> PERSONALITIES = List.of("cautious", "steady", "aggressive", "reckless");
    private static final int CARRIER_BUILDS = 25;
    private static final float CARRIER_TARGETING_SHARE = 0.9f;

    @BeforeAll
    static void loadRealData() throws Exception {
        RealSkillData.load();
        NpcTestAnchors.install();
        NpcCohesionData.load();
    }

    @AfterAll
    static void clear() {
        NpcCohesionData.clear();
        NpcTestAnchors.uninstall();
        RealSkillData.clear();
    }

    private static long entryCount(String listText) {
        return Arrays.stream(listText.split(";")).filter(entry -> !entry.isBlank()).count();
    }

    @Test
    void everyShippedNpcNodeTagIsInTheVocabularyAndNamesARealType() throws Exception {
        JSONArray rows = NpcCohesionData.rows(NpcNodeTags.DATA_PATH);
        List<String> problems = new ArrayList<>();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.getJSONObject(i);
            String typeId = row.optString("type", "");
            String tagsText = row.optString("tags", "");
            if (SkillTree.getType(typeId) == null) {
                problems.add(typeId + ": no such skill type");
            }
            if (NpcNodeTags.parseTags(typeId, tagsText).size() != entryCount(tagsText)) {
                problems.add(typeId + ": invalid tags '" + tagsText + "'");
            }
        }

        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    @Test
    void everyNodeThatCutsWeaponRangeWorksAgainstLongRange() {
        List<String> problems = new ArrayList<>();
        for (SkillType type : SkillTree.getAllTypes().values()) {
            if (cutsWeaponRange(type) && !type.getTags().contains(STATION_SUBSYSTEM) && NpcNodeTags.of(type).getOrDefault(LONG_RANGE, 0f) >= 0f) {
                problems.add(type.getId());
            }
        }

        assertTrue(problems.isEmpty(), "cut weapon range without a negative long_range NPC tag: " + problems);
    }

    private static boolean cutsWeaponRange(SkillType type) {
        for (HullSize hullSize : List.of(HullSize.FRIGATE, HullSize.DESTROYER, HullSize.CRUISER, HullSize.CAPITAL_SHIP)) {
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
    void luddsLightAndAtAnyCostAreNeverTakenByNpcs() {
        for (String typeId : NEVER_TAKEN) {
            assertTrue(NpcNodeTags.neverTaken(SkillTree.getType(typeId)), typeId);
        }
    }

    @Test
    void everySynergyNamesRealTypes() {
        List<String> problems = new ArrayList<>();
        NpcSynergies.all().forEach((fromTypeId, weightByTarget) -> {
            if (SkillTree.getType(fromTypeId) == null) {
                problems.add("from " + fromTypeId);
            }
            weightByTarget.keySet().stream().filter(toTypeId -> SkillTree.getType(toTypeId) == null).forEach(toTypeId -> problems.add("to " + toTypeId));
        });

        assertTrue(problems.isEmpty(), String.join("\n", problems));
        assertTrue(NpcSynergies.fedBy("sensor_strength").containsKey("league_picket_targeting"));
    }

    @Test
    void everyRoleParsesFullyAndNamesRealPayoffsComplementsAndIntents() throws Exception {
        JSONArray rows = NpcCohesionData.rows(NpcRoles.DATA_PATH);
        List<String> problems = new ArrayList<>();
        assertEquals(rows.length(), NpcRoles.all().size());
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.getJSONObject(i);
            String roleId = row.optString("role", "");
            NpcRole role = NpcRoles.byId(roleId);
            if (role.focus().size() != entryCount(row.optString("focus", ""))) {
                problems.add(roleId + ": invalid focus");
            }
            if (role.fit().size() != entryCount(row.optString("fit", "")) || role.fit().isEmpty()) {
                problems.add(roleId + ": invalid or empty fit");
            }
            role.payoffTypeIds().stream().filter(typeId -> SkillTree.getType(typeId) == null).forEach(typeId -> problems.add(roleId + ": payoff " + typeId));
            role.complementRoleIds().stream().filter(complement -> NpcRoles.byId(complement) == null)
                    .forEach(complement -> problems.add(roleId + ": complement " + complement));
            role.officerIntents().stream().filter(intent -> !OFFICER_INTENTS.contains(intent)).forEach(intent -> problems.add(roleId + ": intent " + intent));
        }

        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    @Test
    void npcBuildsNeverTakeANeverTakenNodeAndAlwaysChooseARole() {
        List<String> factions = new ArrayList<>();
        factions.add(null);
        factions.addAll(SkillTags.FACTION_VOLUMES);
        List<String> problems = new ArrayList<>();
        for (Archetype archetype : NpcArchetypes.ALL) {
            for (String faction : factions) {
                String label = archetype.name() + " / " + faction;
                NpcTreeBuild build = NpcSkillTreeBuilder.generate(archetype.fitted(new NpcBuildRequest(archetype.profile(), null, faction, NpcHullMods.NONE,
                        NpcFreedOp.NONE, NpcSkillTreeBuilder.MAX_NODE_COUNT, NpcTestAnchors.idFor(faction))), new Random(label.hashCode()));
                if (build.roleId() == null) {
                    problems.add(label + ": no role");
                }
                for (String nodeId : build.shipData().getAllocatedNodeIds()) {
                    SkillNode node = SkillTree.get(nodeId);
                    String optionId = build.shipData().getChoiceSelection(nodeId);
                    SkillType option = optionId == null ? null : SkillTree.getType(optionId);
                    if (NpcNodeTags.neverTaken(node.getType()) || NpcNodeTags.neverTaken(option)) {
                        problems.add(label + ": took " + nodeId);
                    }
                }
            }
        }

        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    @Test
    void cruiserAndCapitalCarriersWithoutMostlyBombersTakeUnifiedTargetingCore() {
        List<String> problems = new ArrayList<>();
        for (Archetype archetype : NpcArchetypes.ALL) {
            if (!FIGHTER_CARRIERS.contains(archetype.name())) {
                continue;
            }
            for (String personality : PERSONALITIES) {
                int withTargetingCore = 0;
                for (int buildIndex = 0; buildIndex < CARRIER_BUILDS; buildIndex++) {
                    NpcTreeBuild build = NpcSkillTreeBuilder.generate(archetype.fitted(new NpcBuildRequest(archetype.profile(), null, null,
                            NpcHullMods.NONE, NpcFreedOp.NONE, NpcSkillTreeBuilder.MAX_NODE_COUNT, null)).withPersonality(personality),
                            new Random(archetype.name().hashCode() * 31L + buildIndex));
                    boolean took = AllocatedNode.of(build.shipData()).stream()
                            .anyMatch(node -> node.effectiveType().getId().equals(UNIFIED_TARGETING_CORE));
                    withTargetingCore += took ? 1 : 0;
                }
                if (withTargetingCore < CARRIER_BUILDS * CARRIER_TARGETING_SHARE) {
                    problems.add(archetype.name() + " / " + personality + ": " + withTargetingCore + " of " + CARRIER_BUILDS);
                }
            }
        }

        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }
}
