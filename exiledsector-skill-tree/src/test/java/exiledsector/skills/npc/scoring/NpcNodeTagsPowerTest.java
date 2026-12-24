package exiledsector.skills.npc.scoring;

import exiledsector.TestCsv;
import exiledsector.data.CsvRows;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class NpcNodeTagsPowerTest {

    private static final SkillType BUILD_DEFINING = type("build_defining", SkillTier.NOTABLE).build();
    private static final SkillType UTILITY = type("utility", SkillTier.KEYSTONE).build();
    private static final SkillType OFF_SCALE = type("off_scale", SkillTier.NOTABLE).build();
    private static final SkillType UNRATED = type("unrated", SkillTier.NOTABLE).build();
    private static final SkillType WITHOUT_ROW = type("without_row", SkillTier.NOTABLE).build();

    @BeforeEach
    void loadRows() throws Exception {
        TestCsv.load("type", NpcNodeTags.DATA_PATH, new JSONArray("""
                [{"type": "build_defining", "power": "1.6"},
                 {"type": "utility", "power": "0.6"},
                 {"type": "off_scale", "power": "2"},
                 {"type": "unrated", "tags": "burst", "power": ""}]"""), NpcNodeTags::load);
    }

    @Test
    void powerIsReadFromTheScaleAndEverythingElseCountsAsNormal() {
        assertEquals(List.of(1.6f, 0.6f, NpcNodeTags.NORMAL_POWER, NpcNodeTags.NORMAL_POWER, NpcNodeTags.NORMAL_POWER, NpcNodeTags.NORMAL_POWER),
                List.of(NpcNodeTags.powerOf(BUILD_DEFINING), NpcNodeTags.powerOf(UTILITY), NpcNodeTags.powerOf(OFF_SCALE),
                        NpcNodeTags.powerOf(UNRATED), NpcNodeTags.powerOf(WITHOUT_ROW), NpcNodeTags.powerOf(null)));
    }

    @Test
    void onlyValuesOnTheScaleParse() {
        assertEquals(1f, NpcNodeTags.parsePower(new CsvRows(NpcNodeTags.DATA_PATH), "rated", "1"));
        assertNull(NpcNodeTags.parsePower(new CsvRows(NpcNodeTags.DATA_PATH), "rated", "1.2"));
        assertNull(NpcNodeTags.parsePower(new CsvRows(NpcNodeTags.DATA_PATH), "rated", "strong"));
        assertNull(NpcNodeTags.parsePower(new CsvRows(NpcNodeTags.DATA_PATH), "rated", ""));
    }
}
