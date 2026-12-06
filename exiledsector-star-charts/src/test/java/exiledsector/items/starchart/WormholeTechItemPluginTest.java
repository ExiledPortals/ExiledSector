package exiledsector.items.starchart;

import com.fs.starfarer.api.campaign.SpecialItemSpecAPI;
import exiledsector.charts.StarChartSettings;
import exiledsector.charts.wormhole.WormholeGateway;
import exiledsector.compat.VaultsOfKnowledgeCompat;
import exiledsector.i18n.Translation;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class WormholeTechItemPluginTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() {
        when(game.settings().getSpecialItemSpec(anyString())).thenReturn(mock(SpecialItemSpecAPI.class));
    }

    private static WormholeTechItemPlugin plugin(String itemId) {
        WormholeTechItemPlugin plugin = new WormholeTechItemPlugin();
        plugin.setId(itemId);
        return plugin;
    }

    @Test
    void withoutVaultsOfKnowledgeRightClickingTheBlueprintUnlocksTheGatewayAndUsesItUp() {
        WormholeTechItemPlugin blueprint = plugin(WormholeTechItems.BLUEPRINT);

        assertTrue(blueprint.hasRightClickAction());
        assertTrue(blueprint.shouldRemoveOnRightClickAction());
        assertFalse(WormholeGateway.isUnlocked(game.sector()));

        blueprint.performRightClickAction();

        assertTrue(WormholeGateway.isUnlocked(game.sector()));
    }

    @Test
    void withVaultsOfKnowledgeTheBlueprintHasNoRightClickAction() {
        game.enableMods(VaultsOfKnowledgeCompat.MOD_ID);
        WormholeTechItemPlugin blueprint = plugin(WormholeTechItems.BLUEPRINT);

        assertFalse(blueprint.hasRightClickAction());
        assertFalse(blueprint.shouldRemoveOnRightClickAction());
        blueprint.performRightClickAction();
        assertFalse(WormholeGateway.isUnlocked(game.sector()));
    }

    @Test
    void withoutAColonyRequirementTheBlueprintIsRightClickedEvenWithVaultsOfKnowledge() {
        game.enableMods(VaultsOfKnowledgeCompat.MOD_ID);
        game.luna().set(StarChartSettings.NO_COLONY_FIELD_ID, true);
        StarChartSettings.reloadSettings();
        WormholeTechItemPlugin blueprint = plugin(WormholeTechItems.BLUEPRINT);

        assertTrue(blueprint.hasRightClickAction());
        blueprint.performRightClickAction();
        assertTrue(WormholeGateway.isUnlocked(game.sector()));
        assertEquals("Right-click to unlock the Outer Reach Atlas ability.",
                Translation.text(WormholeTechItemPlugin.usageKey(WormholeTechItems.BLUEPRINT, false, true)));
        assertEquals(WormholeTechItemPlugin.usageKey(WormholeTechItems.UPGRADE_ARRAY, false),
                WormholeTechItemPlugin.usageKey(WormholeTechItems.UPGRADE_ARRAY, false, true));
    }

    @Test
    void theUpgradesNeverHaveARightClickAction() {
        assertFalse(plugin(WormholeTechItems.UPGRADE_ARRAY).hasRightClickAction());
        assertFalse(plugin(WormholeTechItems.UPGRADE_NEXUS).hasRightClickAction());
    }

    @Test
    void theUsageLineFollowsWhetherVaultsOfKnowledgeIsOn() {
        assertEquals("Right-click to unlock the Wormhole Gateway structure.",
                Translation.text(WormholeTechItemPlugin.usageKey(WormholeTechItems.BLUEPRINT, false)));
        assertEquals("Store in a Research Facility to research the Wormhole Gateway.",
                Translation.text(WormholeTechItemPlugin.usageKey(WormholeTechItems.BLUEPRINT, true)));
        assertEquals("Store in a Research Facility to research the Gateway Array, then upgrade your gateway.",
                Translation.text(WormholeTechItemPlugin.usageKey(WormholeTechItems.UPGRADE_ARRAY, true)));
        assertEquals("Store in a Research Facility to research the Gateway Nexus, then upgrade your gateway.",
                Translation.text(WormholeTechItemPlugin.usageKey(WormholeTechItems.UPGRADE_NEXUS, true)));
        assertTrue(Translation.has(WormholeTechItemPlugin.usageKey(WormholeTechItems.UPGRADE_NEXUS, false)));
    }
}
