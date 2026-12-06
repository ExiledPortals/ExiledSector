package exiledsector.ui;

import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import exiledsector.items.hull.HullUpgradesSetting;
import exiledsector.testkit.TestLuna;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HullItemsLevelNoticeTest {

    @Test
    void showsBelowTheConfiguredLevel() {
        unlockAtLevel(12);

        assertNotNull(HullItemsLevelNotice.forSector(sectorAtLevel(11)));
    }

    @Test
    void showsBelowTheDefaultLevel() {
        assertNotNull(HullItemsLevelNotice.forSector(sectorAtLevel(HullUpgradesSetting.DEFAULT_UNLOCK_LEVEL - 1)));
    }

    @Test
    void hiddenOnceThePlayerReachesTheLevel() {
        unlockAtLevel(12);

        assertNull(HullItemsLevelNotice.forSector(sectorAtLevel(12)));
    }

    private static void unlockAtLevel(int level) {
        try (TestLuna luna = new TestLuna()) {
            luna.set(HullUpgradesSetting.UNLOCK_LEVEL_FIELD_ID, level);
            HullUpgradesSetting.UNLOCK_LEVEL.reload();
        }
    }

    private static SectorAPI sectorAtLevel(int level) {
        SectorAPI sector = mock(SectorAPI.class);
        MutableCharacterStatsAPI playerStats = mock(MutableCharacterStatsAPI.class);
        when(sector.getPlayerStats()).thenReturn(playerStats);
        when(playerStats.getLevel()).thenReturn(level);
        return sector;
    }
}
