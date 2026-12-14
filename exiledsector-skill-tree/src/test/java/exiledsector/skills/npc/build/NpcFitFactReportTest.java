package exiledsector.skills.npc.build;

import exiledsector.skills.AllocatedNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.build.NpcArchetypes.Archetype;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.ship.NpcRoleFact;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.StringJoiner;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class NpcFitFactReportTest {

    private static final List<Integer> NODE_COUNTS = List.of(25, 40);
    private static final int BUILDS_PER_CELL = 8;
    private static final Path REPORT_FILE = Path.of("target", "npc-fit-facts-report.txt");

    @BeforeAll
    static void loadRealData() throws Exception {
        RealSkillData.load();
        NpcTestAnchors.install();
        NpcCohesionData.load();
    }

    private static List<String> rowTypeIds() throws Exception {
        JSONArray rows = NpcCohesionData.rows(NpcNodeTags.DATA_PATH);
        List<String> typeIds = new ArrayList<>();
        for (int index = 0; index < rows.length(); index++) {
            String typeId = rows.getJSONObject(index).optString("type").trim();
            boolean hasFactRow = !rows.getJSONObject(index).optString("never").isBlank() || !rows.getJSONObject(index).optString("first").isBlank();
            if (hasFactRow && !NpcNodeTags.neverTaken(SkillTree.getType(typeId))) {
                typeIds.add(typeId);
            }
        }
        return typeIds;
    }

    private static String heldFitFacts(Archetype archetype, NpcWeaponShare weaponShare) {
        StringJoiner held = new StringJoiner(" ");
        for (NpcRoleFact fact : EnumSet.range(NpcRoleFact.BALLISTIC_HALF, NpcRoleFact.FLUX_COMFORTABLE)) {
            if (fact != NpcRoleFact.PROJECTILE_SHARE && fact.valueFor(archetype.profile(), weaponShare) > 0f) {
                held.add(fact.id());
            }
        }
        return String.format("%s (weapon flux %.2f of dissipation)", held, weaponShare.fitFacts().weaponFluxRatio());
    }

    @Test
    void reportsFitFactsRowsAndFirstGoalsTakenPerArchetype() throws Exception {
        assumeTrue(VanillaWeaponData.available(), "No vanilla game data at " + VanillaWeaponData.GAME_DATA_FOLDER);
        List<String> lines = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        List<String> typeIds = rowTypeIds();
        for (Archetype archetype : NpcArchetypes.ALL) {
            NpcWeaponShare weaponShare = archetype.surveyedWeaponShare();
            List<String> neverIds = new ArrayList<>();
            List<String> firstIds = new ArrayList<>();
            for (String typeId : typeIds) {
                SkillType type = SkillTree.getType(typeId);
                if (NpcNodeTags.neverTakenBy(type, archetype.profile(), weaponShare)) {
                    neverIds.add(typeId);
                } else if (NpcNodeTags.takenFirstBy(type, archetype.profile(), weaponShare)) {
                    firstIds.add(typeId);
                }
            }
            lines.add(archetype.name() + ": " + heldFitFacts(archetype, weaponShare));
            lines.add("  never: " + String.join(", ", neverIds));
            lines.add("  first: " + String.join(", ", firstIds) + takenCounts(archetype, firstIds, neverIds, problems));
        }
        Files.createDirectories(REPORT_FILE.getParent());
        Files.write(REPORT_FILE, lines, StandardCharsets.UTF_8);
        lines.forEach(System.out::println);

        assertEquals(List.of(), problems);
    }

    private static String takenCounts(Archetype archetype, List<String> firstIds, List<String> neverIds, List<String> problems) {
        Map<String, Integer> takenByType = new TreeMap<>();
        StringJoiner counts = new StringJoiner("; ", "   taken ", "");
        for (int nodeCount : NODE_COUNTS) {
            int builds = 0;
            for (int buildIndex = 0; buildIndex < BUILDS_PER_CELL; buildIndex++) {
                NpcBuildRequest request = archetype.surveyed(archetype.requestWithHullMods(nodeCount).build());
                NpcTreeBuild build = NpcSkillTreeBuilder.generate(request, new Random(archetype.name().hashCode() * 7L + nodeCount * 31L + buildIndex));
                builds++;
                for (AllocatedNode allocated : AllocatedNode.of(build.shipData())) {
                    String typeId = allocated.effectiveType().getId();
                    if (firstIds.contains(typeId)) {
                        takenByType.merge(typeId + " at " + nodeCount, 1, Integer::sum);
                    }
                    if (neverIds.contains(typeId)) {
                        problems.add(archetype.name() + " took " + typeId);
                    }
                }
            }
            for (String typeId : firstIds) {
                counts.add(typeId + " " + takenByType.getOrDefault(typeId + " at " + nodeCount, 0) + "/" + builds + " at " + nodeCount);
            }
        }
        return firstIds.isEmpty() ? "" : counts.toString();
    }
}
