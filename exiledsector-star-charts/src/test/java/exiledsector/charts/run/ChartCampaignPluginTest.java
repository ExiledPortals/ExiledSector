package exiledsector.charts.run;

import com.fs.starfarer.api.PluginPick;
import com.fs.starfarer.api.campaign.CampaignPlugin;
import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.ReputationActionResponsePlugin;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.CoreReputationPlugin.RepActionEnvelope;
import com.fs.starfarer.api.impl.campaign.CoreReputationPlugin.RepActions;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.LiveAnomalyRuns;
import exiledsector.charts.anomaly.RunFactionDress;
import exiledsector.charts.anomaly.breach.SpatialBreach;
import exiledsector.charts.anomaly.relay.RelayDialog;
import exiledsector.charts.anomaly.relay.RelayKind;
import exiledsector.charts.anomaly.relay.RelayNetwork;
import exiledsector.charts.phasing.PhaseGateDialog;
import exiledsector.charts.phasing.PhasePull;
import exiledsector.charts.wormhole.ChartWormholeDialog;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChartCampaignPluginTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private static SectorEntityToken wormhole(String roleTag) {
        SectorEntityToken entity = mock(SectorEntityToken.class);
        when(entity.hasTag(ChartIds.ENTITY_TAG)).thenReturn(true);
        when(entity.hasTag(roleTag)).thenReturn(true);
        return entity;
    }

    @Test
    void isTransientSoItIsNeverSaved() {
        assertTrue(new ChartCampaignPlugin().isTransient());
        assertEquals(ChartCampaignPlugin.ID, new ChartCampaignPlugin().getId());
    }

    @Test
    void picksOurDialogForBothWormholes() {
        for (String roleTag : new String[]{ChartIds.OUTER_WORMHOLE_TAG, ChartIds.INNER_WORMHOLE_TAG}) {
            PluginPick<InteractionDialogPlugin> pick = new ChartCampaignPlugin().pickInteractionDialogPlugin(wormhole(roleTag));

            assertInstanceOf(ChartWormholeDialog.class, pick.plugin);
            assertEquals(CampaignPlugin.PickPriority.MOD_SPECIFIC, pick.priority);
        }
    }

    private static SectorEntityToken relay() {
        SectorEntityToken relay = mock(SectorEntityToken.class);
        MemoryAPI memory = mock(MemoryAPI.class);
        when(relay.hasTag(RelayNetwork.RELAY_TAG)).thenReturn(true);
        when(relay.getMemoryWithoutUpdate()).thenReturn(memory);
        when(memory.getString(RelayNetwork.KIND_MEMORY_KEY)).thenReturn(RelayKind.NAV_BUOY.key());
        return relay;
    }

    @Test
    void picksOurDialogForRelayNetworkRelaysOverVanillasObjectiveDialog() {
        game.sector();
        SectorEntityToken relay = LiveAnomalyRuns.placedIn(relay(), LiveAnomalyRuns.systemWith(RelayNetwork.ANOMALY_ID));

        PluginPick<InteractionDialogPlugin> pick = new ChartCampaignPlugin().pickInteractionDialogPlugin(relay);

        assertInstanceOf(RelayDialog.class, pick.plugin);
        assertEquals(CampaignPlugin.PickPriority.MOD_SPECIFIC, pick.priority);
    }

    @Test
    void picksThePhaseGateDialogForAPhaseGate() {
        game.sector();
        SectorEntityToken phaseGate = mock(SectorEntityToken.class);
        when(phaseGate.getCustomEntityType()).thenReturn(PhasePull.GATE_TYPE);

        PluginPick<InteractionDialogPlugin> pick = new ChartCampaignPlugin().pickInteractionDialogPlugin(phaseGate);

        assertInstanceOf(PhaseGateDialog.class, pick.plugin);
        assertEquals(CampaignPlugin.PickPriority.MOD_SPECIFIC, pick.priority);
    }

    @Test
    void leavesEveryOtherEntityToTheGame() {
        game.sector();
        SectorEntityToken outsideAnyRun = relay();
        StarSystemAPI system = LiveAnomalyRuns.systemWith(SpatialBreach.ANOMALY_ID);
        SectorEntityToken breachCore = LiveAnomalyRuns.placedIn(mock(SectorEntityToken.class), system);
        when(breachCore.hasTag(SpatialBreach.CORE_TAG)).thenReturn(true);
        SectorEntityToken relayWithoutANetwork = LiveAnomalyRuns.placedIn(relay(), system);

        assertNull(new ChartCampaignPlugin().pickInteractionDialogPlugin(mock(SectorEntityToken.class)));
        assertNull(new ChartCampaignPlugin().pickInteractionDialogPlugin(outsideAnyRun));
        assertNull(new ChartCampaignPlugin().pickInteractionDialogPlugin(breachCore));
        assertNull(new ChartCampaignPlugin().pickInteractionDialogPlugin(relayWithoutANetwork));
        assertNull(new ChartCampaignPlugin().pickInteractionDialogPlugin(null));
    }

    private void placePlayer(boolean inChart) {
        StarSystemAPI location = mock(StarSystemAPI.class);
        when(location.hasTag(ChartIds.SYSTEM_TAG)).thenReturn(inChart);
        when(game.playerFleet().getContainingLocation()).thenReturn(location);
    }

    private static RepActionEnvelope envelope(RepActions action) {
        return new RepActionEnvelope(action);
    }

    @Test
    void realFactionsKeepTheirReputationInsideAndOutsideCharts() {
        placePlayer(false);
        assertNull(new ChartCampaignPlugin().pickReputationActionResponsePlugin(envelope(RepActions.COMBAT_NORMAL), Factions.PIRATES));

        placePlayer(true);
        assertNull(new ChartCampaignPlugin().pickReputationActionResponsePlugin(envelope(RepActions.COMBAT_NORMAL), Factions.PIRATES));
        assertNull(new ChartCampaignPlugin().pickReputationActionResponsePlugin(RepActions.TRANSPONDER_OFF, Factions.PIRATES));
    }

    @Test
    void neverChangesRepWithTheRunFactionCopies() {
        placePlayer(true);

        for (String copyId : RunFactionDress.SKIRMISH_FACTION_IDS) {
            PluginPick<ReputationActionResponsePlugin> pick = new ChartCampaignPlugin()
                    .pickReputationActionResponsePlugin(envelope(RepActions.COMBAT_NORMAL), copyId);

            assertEquals(CampaignPlugin.PickPriority.MOD_SPECIFIC, pick.priority);
            assertEquals(0f, pick.plugin.handlePlayerReputationAction(RepActions.COMBAT_NORMAL, copyId).delta);
        }
    }
}
