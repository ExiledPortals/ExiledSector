package exiledsector.effects;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.EngagementResultForFleetAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.combat.EngagementResultAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.MutableFleetStatsAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.util.DynamicStatsAPI;
import exiledsector.items.custody.SocketCustody;
import exiledsector.skills.skilleffect.logistics.FleetWideEffects;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PlayerEngagementPipelineTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private FleetDataAPI fleetData;
    private MutableStat salvageMult;

    @BeforeEach
    void setUp() {
        CampaignFleetAPI playerFleet = game.playerFleet();
        fleetData = game.playerFleetData();
        MutableFleetStatsAPI fleetStats = mock(MutableFleetStatsAPI.class);
        DynamicStatsAPI fleetDynamic = mock(DynamicStatsAPI.class);
        when(playerFleet.getStats()).thenReturn(fleetStats);
        when(fleetStats.getDynamic()).thenReturn(fleetDynamic);
        salvageMult = mock(MutableStat.class);
        when(fleetDynamic.getStat(Stats.BATTLE_SALVAGE_MULT_FLEET)).thenReturn(salvageMult);
    }

    private static EngagementResultAPI wonEngagement(List<FleetMemberAPI> playerLosses, List<FleetMemberAPI> enemyDestroyed,
                                                     List<FleetMemberAPI> enemyDisabled) {
        EngagementResultForFleetAPI player = mock(EngagementResultForFleetAPI.class);
        when(player.getDestroyed()).thenReturn(playerLosses);
        EngagementResultForFleetAPI enemy = mock(EngagementResultForFleetAPI.class);
        when(enemy.getDestroyed()).thenReturn(enemyDestroyed);
        when(enemy.getDisabled()).thenReturn(enemyDisabled);
        EngagementResultAPI result = mock(EngagementResultAPI.class);
        when(result.didPlayerWin()).thenReturn(true);
        when(result.getWinnerResult()).thenReturn(player);
        when(result.getLoserResult()).thenReturn(enemy);
        return result;
    }

    @Test
    void theRealPipelineRunsLossesTreesXpCrewLootThenSalvage() {
        List<String> calls = new ArrayList<>();
        ItemLootListener itemLootListener = mock(ItemLootListener.class);
        doAnswer(invocation -> calls.add("loot")).when(itemLootListener).holdLoot(any());
        EngagementResultAPI result = wonEngagement(List.of(), List.of(), List.of());

        try (MockedStatic<SocketCustody> socketCustody = Mockito.mockStatic(SocketCustody.class);
             MockedStatic<ShipTreeSync> treeSync = Mockito.mockStatic(ShipTreeSync.class);
             MockedStatic<CombatXpAward> xpAward = Mockito.mockStatic(CombatXpAward.class);
             MockedStatic<FleetCrewLedgerSettlement> crewSettlement = Mockito.mockStatic(FleetCrewLedgerSettlement.class);
             MockedStatic<FleetWideEffects> fleetWideEffects = Mockito.mockStatic(FleetWideEffects.class)) {
            socketCustody.when(() -> SocketCustody.recordLostInCombat(any())).thenAnswer(invocation -> calls.add("losses"));
            treeSync.when(() -> ShipTreeSync.afterPlayerEngagement(any())).thenAnswer(invocation -> calls.add("trees"));
            xpAward.when(() -> CombatXpAward.award(any())).thenAnswer(invocation -> calls.add("xp"));
            crewSettlement.when(FleetCrewLedgerSettlement::schedule).thenAnswer(invocation -> calls.add("crew"));
            fleetWideEffects.when(() -> FleetWideEffects.recomputeSalvageBonus(any())).thenAnswer(invocation -> calls.add("salvage"));

            PlayerEngagementPipeline.create(itemLootListener).reportPlayerEngagement(result);

            socketCustody.verify(() -> SocketCustody.recordLostInCombat(Set.of()));
        }

        assertEquals(List.of("losses", "trees", "xp", "crew", "loot", "salvage"), calls);
    }
}
