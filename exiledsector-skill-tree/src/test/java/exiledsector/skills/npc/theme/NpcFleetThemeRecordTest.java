package exiledsector.skills.npc.theme;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.campaign.rules.Memory;
import exiledsector.testkit.TestFleet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class NpcFleetThemeRecordTest {

    private static final long SEED = -4_611_686_018_427_387_904L;

    @BeforeEach
    void setUp() throws Exception {
        TestFleetThemes.loadSiegeAndRaiders();
    }

    @Test
    void theThemeAndSeedAreReadBackFromFleetMemory() {
        CampaignFleetAPI fleet = TestFleet.fleet().faction("hegemony").build();

        NpcFleetThemeRecord.write(fleet.getMemoryWithoutUpdate(), SEED, NpcFleetThemes.byId("siege"));

        assertSame(NpcFleetThemes.byId("siege"), NpcFleetThemeRecord.themeOf(fleet));
        assertEquals(SEED, NpcFleetThemeRecord.seedOf(fleet.getMemoryWithoutUpdate()));
        assertEquals(Map.of("artillery", 3f), NpcFleetThemeRecord.roleWeightsOf(fleet));
    }

    @Test
    void theStoredThemeSurvivesAReloadOfTheThemeTable() throws Exception {
        CampaignFleetAPI fleet = TestFleet.fleet().faction("pirates").build();
        NpcFleetThemeRecord.write(fleet.getMemoryWithoutUpdate(), SEED, NpcFleetThemes.byId("raiders"));

        TestFleetThemes.loadSiegeAndRaiders();

        assertEquals("raiders", NpcFleetThemeRecord.themeOf(fleet).id());
        assertEquals(SEED, NpcFleetThemeRecord.seedOf(fleet.getMemoryWithoutUpdate()));
    }

    @Test
    void fleetsSavedWithoutAThemeReadAsUnthemed() {
        CampaignFleetAPI fleet = TestFleet.fleet().faction("hegemony").build();
        MemoryAPI removedTheme = new Memory();
        removedTheme.set(NpcFleetThemeRecord.THEME_MEMORY_KEY, "theme_since_removed");
        removedTheme.set(NpcFleetThemeRecord.SEED_MEMORY_KEY, "not a seed");

        assertNull(NpcFleetThemeRecord.themeOf(fleet));
        assertNull(NpcFleetThemeRecord.seedOf(fleet.getMemoryWithoutUpdate()));
        assertFalse(NpcFleetThemeRecord.isRolled(fleet.getMemoryWithoutUpdate()));
        assertEquals(Map.of(), NpcFleetThemeRecord.roleWeightsOf(fleet));
        assertNull(NpcFleetThemeRecord.themeOf(removedTheme));
        assertNull(NpcFleetThemeRecord.seedOf(removedTheme));
        assertNull(NpcFleetThemeRecord.themeOf((CampaignFleetAPI) null));
    }
}
