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

import java.util.List;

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
    void whileStarChartsAreOffTheBlueprintCannotBeUsedOrUsedUp() {
        game.luna().set(StarChartSettings.ENABLED_FIELD_ID, false);
        StarChartSettings.reloadSettings();
        WormholeTechItemPlugin blueprint = plugin(WormholeTechItems.BLUEPRINT);

        assertFalse(blueprint.hasRightClickAction());
        assertFalse(blueprint.shouldRemoveOnRightClickAction());
        blueprint.performRightClickAction();
        assertFalse(WormholeGateway.isUnlocked(game.sector()));
        assertEquals("wormholeTech.tooltip.disabled", WormholeTechItemPlugin.tooltipKey(WormholeTechItems.BLUEPRINT, false));
        assertTrue(Translation.has(WormholeTechItemPlugin.tooltipKey(WormholeTechItems.BLUEPRINT, false)));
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
        assertEquals("wormholeTech.tooltip.blueprint.atlas", WormholeTechItemPlugin.usageKey(WormholeTechItems.BLUEPRINT, false, true));
        assertTrue(Translation.has(WormholeTechItemPlugin.usageKey(WormholeTechItems.BLUEPRINT, false, true)));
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
        assertEquals("wormholeTech.tooltip.blueprint.rightClick", WormholeTechItemPlugin.usageKey(WormholeTechItems.BLUEPRINT, false));
        assertEquals("wormholeTech.tooltip.blueprint.research", WormholeTechItemPlugin.usageKey(WormholeTechItems.BLUEPRINT, true));
        assertEquals("wormholeTech.tooltip.upgrade.advanced", WormholeTechItemPlugin.usageKey(WormholeTechItems.UPGRADE_ARRAY, true));
        assertEquals("wormholeTech.tooltip.upgrade.perfected", WormholeTechItemPlugin.usageKey(WormholeTechItems.UPGRADE_NEXUS, true));
        assertEquals("wormholeTech.tooltip.upgrade.noResearch", WormholeTechItemPlugin.usageKey(WormholeTechItems.UPGRADE_NEXUS, false));
        for (String itemId : List.of(WormholeTechItems.BLUEPRINT, WormholeTechItems.UPGRADE_ARRAY, WormholeTechItems.UPGRADE_NEXUS)) {
            for (boolean researchMod : new boolean[] {false, true}) {
                assertTrue(Translation.has(WormholeTechItemPlugin.usageKey(itemId, researchMod)), itemId + " " + researchMod);
            }
        }
    }
}
