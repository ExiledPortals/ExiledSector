package exiledsector.charts.wormhole;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.campaign.rules.Memory;
import exiledsector.charts.atlas.AtlasState;
import exiledsector.compat.VaultsOfKnowledgeCompat;
import exiledsector.items.starchart.WormholeTechItems;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class GatewayUpgradeRewardsTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private MockedStatic<VaultsOfKnowledgeCompat> vaults;
    private final MemoryAPI sectorMemory = new Memory();
    private CargoAPI cargo;

    @BeforeEach
    void setUp() {
        when(game.sector().getMemoryWithoutUpdate()).thenReturn(sectorMemory);
        cargo = game.cargo();
        vaults = Mockito.mockStatic(VaultsOfKnowledgeCompat.class);
        vaults.when(VaultsOfKnowledgeCompat::isModEnabled).thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        vaults.close();
    }

    private static SpecialItemData item(String itemId) {
        return argThat(data -> data != null && itemId.equals(data.getId()) && data.getData() == null);
    }

    @Test
    void aRunBelowTheArrayTierGrantsNothing() {
        assertEquals(List.of(), GatewayUpgradeRewards.completed(game.sector(), GatewayUpgradeRewards.ARRAY_EARNED_TIER - 1));

        verify(cargo, never()).addSpecial(any(), anyFloat());
        verify(game.sector(), never()).addTransientScript(any());
    }

    @Test
    void aRunAtTheArrayTierGrantsTheArrayUpgradeOnceAndQueuesThePopup() {
        assertEquals(List.of(WormholeTechItems.UPGRADE_ARRAY), GatewayUpgradeRewards.completed(game.sector(), GatewayUpgradeRewards.ARRAY_EARNED_TIER));
        assertEquals(List.of(), GatewayUpgradeRewards.completed(game.sector(), GatewayUpgradeRewards.NEXUS_EARNED_TIER - 1));

        verify(cargo, times(1)).addSpecial(item(WormholeTechItems.UPGRADE_ARRAY), eq(1f));
        assertEquals(List.of(WormholeTechItems.UPGRADE_ARRAY), GatewayUpgradeRewards.pending(game.sector()));
        verify(game.sector()).addTransientScript(argThat((EveryFrameScript script) -> script instanceof GatewayUpgradeNotice));
    }

    @Test
    void aRunAtTheNexusTierOnAFreshSaveGrantsBoth() {
        assertEquals(List.of(WormholeTechItems.UPGRADE_ARRAY, WormholeTechItems.UPGRADE_NEXUS),
                GatewayUpgradeRewards.completed(game.sector(), GatewayUpgradeRewards.NEXUS_EARNED_TIER));

        verify(cargo).addSpecial(item(WormholeTechItems.UPGRADE_ARRAY), eq(1f));
        verify(cargo).addSpecial(item(WormholeTechItems.UPGRADE_NEXUS), eq(1f));
        assertTrue(sectorMemory.getBoolean(GatewayUpgradeRewards.ARRAY_GRANTED));
        assertTrue(sectorMemory.getBoolean(GatewayUpgradeRewards.NEXUS_GRANTED));
        assertEquals(List.of(WormholeTechItems.UPGRADE_ARRAY, WormholeTechItems.UPGRADE_NEXUS),
                GatewayUpgradeRewards.pending(game.sector()));
    }

    @Test
    void nothingDropsWithoutVaultsOfKnowledge() {
        vaults.when(VaultsOfKnowledgeCompat::isModEnabled).thenReturn(false);

        assertEquals(List.of(), GatewayUpgradeRewards.completed(game.sector(), 16));
        verify(cargo, never()).addSpecial(any(), anyFloat());
    }

    @Test
    void loadingASaveThatAlreadyClearedHighTiersGrantsTheMissingUpgrades() {
        AtlasState state = new AtlasState(1L);
        state.clearTier(GatewayUpgradeRewards.ARRAY_EARNED_TIER - 1);
        state.clearTier(GatewayUpgradeRewards.NEXUS_EARNED_TIER + 1);
        game.persistentData().put(AtlasState.PERSISTENT_KEY, state);
        sectorMemory.set(GatewayUpgradeRewards.ARRAY_GRANTED, true);

        GatewayUpgradeRewards.onGameLoad(game.sector());

        verify(cargo, never()).addSpecial(item(WormholeTechItems.UPGRADE_ARRAY), anyFloat());
        verify(cargo).addSpecial(item(WormholeTechItems.UPGRADE_NEXUS), eq(1f));
        assertEquals(List.of(WormholeTechItems.UPGRADE_NEXUS), GatewayUpgradeRewards.pending(game.sector()));
    }

    @Test
    void aPopupQueuedBeforeASaveIsShownAgainAfterLoading() {
        sectorMemory.set(GatewayUpgradeRewards.PENDING_KEY, WormholeTechItems.UPGRADE_ARRAY);

        GatewayUpgradeRewards.onGameLoad(game.sector());

        verify(game.sector()).addTransientScript(argThat((EveryFrameScript script) -> script instanceof GatewayUpgradeNotice));
        GatewayUpgradeRewards.clearPending(game.sector());
        assertEquals(List.of(), GatewayUpgradeRewards.pending(game.sector()));
    }
}
