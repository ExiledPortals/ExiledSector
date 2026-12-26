package exiledsector.skills.npc.report;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class NpcPaperSeedSweepTest {

    @Test
    void sweepsTheChosenFactionsOverEverySeed() throws Exception {
        assumeTrue(!NpcPaperSeedSweep.sweptFactions().isEmpty(), "runs only with -D" + NpcPaperSeedSweep.FACTIONS_PROPERTY + "=<faction ids>");
        assumeTrue(NpcPaperFleets.available(), "no vanilla game data");
        String text = NpcPaperCombatReport.runInOwnJvm(NpcPaperSeedSweep.class, "npc_paper_seed_sweep", Path.of("target"));
        Path written = Path.of("target", "npc_paper_seed_sweep.txt");
        Files.createDirectories(written.getParent());
        Files.writeString(written, text, StandardCharsets.UTF_8);
        System.out.print(text);

        for (String factionId : NpcPaperSeedSweep.sweptFactions()) {
            assertTrue(text.contains("\n" + factionId + " "), factionId + " has no sweep table");
        }
    }
}
