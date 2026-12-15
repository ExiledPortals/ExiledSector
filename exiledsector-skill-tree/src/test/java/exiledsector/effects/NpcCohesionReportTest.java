package exiledsector.effects;

import exiledsector.ProjectFiles;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class NpcCohesionReportTest {

    static final Path REPORT_FILE = Path.of("exiledsector-skill-tree/src/test/resources/npc/cohesion_report.txt");
    private static final String RUN_PROPERTY = "exiledsector.npcCohesion";

    @Test
    void writesTheCohesionReport() throws Exception {
        assumeTrue(Boolean.getBoolean(RUN_PROPERTY), "runs only with -D" + RUN_PROPERTY + "=true");
        assumeTrue(NpcPaperFleets.available(), "no vanilla game data");
        String text = NpcPaperCombatReport.runInOwnJvm(NpcCohesionReport.class, "npc_cohesion", Path.of("target"));
        Path report = ProjectFiles.projectRoot().resolve(REPORT_FILE);
        Files.createDirectories(report.getParent());
        Files.writeString(report, text, StandardCharsets.UTF_8);

        assertFalse(text.isBlank());
    }
}
