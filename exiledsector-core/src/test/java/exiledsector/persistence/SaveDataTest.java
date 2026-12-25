package exiledsector.persistence;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SaveDataTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @AfterEach
    void finishLoading() {
        Global.LOADING_SAVE = false;
    }

    private void playTheRunningGame() {
        game.persistentData().put("key", "running game");
        SaveData.findOrNull("key", String.class);
    }

    private Map<String, Object> installTheLoadedSave() {
        SectorAPI loadedSector = mock(SectorAPI.class);
        Map<String, Object> loadedData = new HashMap<>(Map.of("key", "loaded save"));
        when(loadedSector.getPersistentData()).thenReturn(loadedData);
        when(Global.getSector()).thenReturn(loadedSector);
        return loadedData;
    }

    @Test
    void whileASaveIsReadOverTheRunningGameItsDataIsBlankAndUntouched() {
        playTheRunningGame();
        Global.LOADING_SAVE = true;

        assertNull(SaveData.findOrNull("key", String.class));
        SaveData.put("key", "written while reading");

        assertEquals("running game", game.persistentData().get("key"));
    }

    @Test
    void onceTheLoadedSaveIsInstalledItIsReadAndWrittenWhileModsStillRunTheirGameLoad() {
        playTheRunningGame();
        Global.LOADING_SAVE = true;
        Map<String, Object> loadedData = installTheLoadedSave();

        assertEquals("loaded save", SaveData.findOrNull("key", String.class));
        SaveData.put("repaired", true);

        assertEquals(true, loadedData.get("repaired"));
    }

    @Test
    void theLoadedSaveStaysReadableAfterLoadingFinishes() {
        playTheRunningGame();
        Global.LOADING_SAVE = true;
        installTheLoadedSave();
        SaveData.findOrNull("key", String.class);
        Global.LOADING_SAVE = false;

        assertEquals("loaded save", SaveData.findOrNull("key", String.class));
    }

    @Test
    void afterARestartTheBlankSectorThereIsReadsAsBlank() {
        game.sector();
        Global.LOADING_SAVE = true;

        assertNull(SaveData.findOrNull("key", String.class));
    }

    @Test
    void whileASaveIsReadOverTheRunningGameAShipsTreeThereIsOutOfReach() {
        playTheRunningGame();
        ShipSkillData runningGameTree = ShipSkillDataManager.get("ship-a");
        FleetMemberAPI member = TestMember.member("ship-a").variantTags(ShipRecords.SHIP_TAG_PREFIX + "ship-a").build();
        Global.LOADING_SAVE = true;

        assertTrue(ShipRecords.savedTreeOutOfReach(member, member.getVariant()));
        assertTrue(ShipRecords.resolve(member, member.getVariant()).isBlank());

        Global.LOADING_SAVE = false;
        assertSame(runningGameTree, ShipRecords.resolve(member, member.getVariant()));
    }
}
