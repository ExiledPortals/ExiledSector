package exiledsector.skills.npc.report;

import exiledsector.ProjectFiles;
import exiledsector.skills.npc.modpool.ModPool;
import exiledsector.skills.npc.modpool.ModProfiles;
import exiledsector.skills.npc.modpool.ModSetSampler;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class NpcModPoolReportTest {

    static final Path REPORT_FILE = Path.of("exiledsector-skill-tree/src/test/resources/npc/mod_pool_report.txt");
    private static final String RUN_PROPERTY = "exiledsector.npcModPool";

    @Test
    void writesTheModPoolReport() throws Exception {
        assumeTrue(Boolean.getBoolean(RUN_PROPERTY), "runs only with -D" + RUN_PROPERTY + "=true");
        assumeTrue(NpcPaperFleets.available() && ModPool.available(), "no vanilla game data or no mod folders");
        ModPool pool = ModPool.scan();
        ModProfiles againstVanilla = ModProfiles.againstVanilla();
        List<ModProfiles.ModProfile> profiles = new ArrayList<>();
        pool.mods().forEach(mod -> profiles.add(againstVanilla.of(mod)));
        List<ModSetSampler.ModSet> sets = NpcModPoolReport.sampledSets(pool, profiles);
        long[] seeds = NpcCohesionReport.seeds();

        List<NpcModPoolReport.SetResult> results = NpcModPoolReport.measure(sets, seeds, true);
        String text = NpcModPoolReport.text(pool, profiles, sets, results, seeds);
        Path report = ProjectFiles.projectRoot().resolve(REPORT_FILE);
        Files.createDirectories(report.getParent());
        Files.writeString(report, text, StandardCharsets.UTF_8);

        for (ModSetSampler.ModSet set : sets) {
            for (String modId : set.modIds()) {
                assertFalse(ModPool.neverLoaded(modId, pool.mod(modId).name()), set.name() + " holds " + modId);
            }
        }
        for (NpcModPoolReport.SetResult result : results) {
            assertEquals(List.of(), result.failures(), result.name() + " threw");
            if (!result.name().equals(NpcModPoolReport.GENERATED_SET)) {
                assertFalse(result.breaksRulesTooOften(), result.name() + " breaks hard armament rules: " + result.samples().unmetRules);
            }
            assertFalse(result.losesToVanillaAutofit(), result.name() + " loses to vanilla autofit");
        }
    }
}
