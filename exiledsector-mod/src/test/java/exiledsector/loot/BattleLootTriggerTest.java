package exiledsector.loot;

import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import exiledsector.items.HullItemRows;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.TestItemRows;
import exiledsector.items.ItemStore;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class BattleLootTriggerTest {

    private static final String BRIDGE_ID = "military_bridge";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private CargoStackAPI lootedBridge;

    @BeforeEach
    void setUp() throws Exception {
        TestItemRows.register(new JSONArray().put(HullItemRows.row(BRIDGE_ID, "bridge", "FLUX_CAPACITY_MULT:4:6", "ARMOR_PERCENT:6:9")));
        lootedBridge = mock(CargoStackAPI.class);
        when(lootedBridge.getSpecialDataIfSpecial()).thenReturn(new ItemData(BRIDGE_ID, 5L).toSpecialItem());
        when(lootedBridge.getSize()).thenReturn(1f);
        when(game.cargo().getStacksCopy()).thenReturn(List.of(lootedBridge));
    }

    private static BattleAPI battle(boolean playerInvolved) {
        BattleAPI battle = mock(BattleAPI.class);
        when(battle.isPlayerInvolved()).thenReturn(playerInvolved);
        return battle;
    }

    @Test
    void lootTakenAfterThePlayersBattleMovesFromCargoIntoStorage() {
        new BattleLootTrigger().reportBattleFinished(null, battle(true));

        assertEquals(List.of(5L), ItemStore.get().owned().stream().map(Item::seed).toList());
        verify(game.cargo()).removeStack(lootedBridge);
    }

    @Test
    void aBattleWithoutThePlayerLeavesTheCargoAlone() {
        new BattleLootTrigger().reportBattleFinished(null, battle(false));

        assertTrue(ItemStore.get().owned().isEmpty());
        verify(game.cargo(), never()).removeStack(lootedBridge);
    }
}
