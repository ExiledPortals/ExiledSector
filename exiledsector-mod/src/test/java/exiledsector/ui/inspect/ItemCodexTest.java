package exiledsector.ui.inspect;

import exiledsector.items.TestItemDefinition;
import exiledsector.items.modifier.ModifierSlot;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.HullItemType;
import exiledsector.items.ItemDefinition;
import exiledsector.items.TestItemRows;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class ItemCodexTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private static ItemDefinition definition(String id, boolean unique, String unlock) {
        TestItemDefinition definition = TestItemDefinition.definition(id, HullItemType.BRIDGE).unlock(unlock);
        return (unique ? definition.unique().uniqueModifiers(PoolEntry.of(ModifierSlot.UNIQUE, "HULL_MULT", 1f, 2f, 1f))
                : definition.prefixes(PoolEntry.of(ModifierSlot.PREFIX, "HULL_MULT", 1f, 2f, 1f))).build();
    }

    @Test
    void lockedUniquesStayHiddenUntilTheirConditionIsMetInThisGame() {
        ItemDefinition gated = definition("gated", true, "defeated_ziggurat");
        ItemDefinition ungated = definition("ungated", true, "");
        ItemDefinition common = definition("common", false, "");

        assertFalse(ItemCodex.isRevealed(gated));
        assertTrue(ItemCodex.isRevealed(ungated));
        assertTrue(ItemCodex.isRevealed(common));

        ItemCodex.refreshUnlocks(game.sector());
        assertFalse(ItemCodex.isRevealed(gated));
    }

    @Test
    void anUnlockOnlyCountsForTheGameItWasCheckedIn() throws Exception {
        ItemDefinition gated = definition("gated", true, "defeated_ziggurat");
        TestItemRows.register(new JSONArray().put(new JSONObject().put("id", "gated").put("section", "bridge")
                .put("unique", "true").put(ItemDefinition.UNIQUE_LINES_COLUMN, "HULL_MULT:1:2").put("unlock", "defeated_ziggurat")));
        game.memory().set("$defeatedZiggurat", true);

        ItemCodex.refreshUnlocks(game.sector());
        assertTrue(ItemCodex.isRevealed(gated));

        game.global().when(Global::getSector).thenReturn(mock(SectorAPI.class));
        assertFalse(ItemCodex.isRevealed(gated));
    }

    @Test
    void chancesShowOneDecimalOrTwoBelowOnePercent() {
        assertEquals("25", ItemCodexEntry.percentText(0.25));
        assertEquals("7.5", ItemCodexEntry.percentText(0.075));
        assertEquals("0.25", ItemCodexEntry.percentText(0.0025));
        assertEquals("0.01", ItemCodexEntry.percentText(0.00001));
        assertEquals("99.9", ItemCodexEntry.percentText(0.99999));
        assertEquals("100", ItemCodexEntry.percentText(1.0));
    }
}
