package exiledsector.domain;

import exiledsector.ExiledSector;
import exiledsector.effects.ShipEffectSources;
import exiledsector.effects.SkillTreeEffectSource;
import exiledsector.effects.SkillTreeLootSource;
import exiledsector.items.ItemDefinition;
import exiledsector.items.hull.HullUpgradeEffectSource;
import exiledsector.items.hull.HullUpgradeLootSource;
import exiledsector.items.hull.HullUpgradesDomain;
import exiledsector.items.hull.HullUpgradesSetting;
import exiledsector.items.subroutine.Subroutine;
import exiledsector.loot.FleetDifficulties;
import exiledsector.loot.LootSources;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.skills.npc.level.NpcTreeConfig;
import exiledsector.testkit.TestLuna;
import exiledsector.ui.inspect.ShipSummaryParts;
import exiledsector.ui.section.SectionShipSummary;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class DomainSwitchesTest {

    @Test
    void switchingHullUpgradesOffDropsItsEffectsLootAndSummaryUntilItIsSwitchedBackOn() {
        switchHullUpgrades(false);

        assertFalse(ShipEffectSources.all().contains(HullUpgradeEffectSource.INSTANCE));
        assertFalse(LootSources.all().contains(HullUpgradeLootSource.INSTANCE));
        assertFalse(ShipSummaryParts.all().contains(SectionShipSummary.INSTANCE));
        assertTrue(ShipEffectSources.all().contains(SkillTreeEffectSource.INSTANCE));

        switchHullUpgrades(true);

        assertTrue(ShipEffectSources.all().contains(HullUpgradeEffectSource.INSTANCE));
        assertTrue(LootSources.all().contains(HullUpgradeLootSource.INSTANCE));
        assertTrue(ShipSummaryParts.all().contains(SectionShipSummary.INSTANCE));
    }

    @Test
    void aSwitchedOffDomainLeavesTheEnabledDomainsButStaysInstalledForItsStateHooks() {
        switchHullUpgrades(false);

        assertFalse(ExiledSector.enabledDomains().stream().anyMatch(HullUpgradesDomain.class::isInstance));
        assertTrue(ExiledSector.domains().stream().anyMatch(HullUpgradesDomain.class::isInstance));

        switchHullUpgrades(true);

        assertTrue(ExiledSector.enabledDomains().stream().anyMatch(HullUpgradesDomain.class::isInstance));
    }

    @Test
    void switchingTheSkillTreeOffDropsItsEffectsAndLootButKeepsHullUpgrades() {
        SkillTreeSetting.setEnabledForTests(false);

        assertFalse(ShipEffectSources.all().contains(SkillTreeEffectSource.INSTANCE));
        assertFalse(LootSources.all().contains(SkillTreeLootSource.INSTANCE));
        assertTrue(ShipEffectSources.all().contains(HullUpgradeEffectSource.INSTANCE));
        assertTrue(LootSources.all().contains(HullUpgradeLootSource.INSTANCE));
    }

    @Test
    void withTheSkillTreeOffShipLevelsAreNotRatedSoLootFallsBackToDeploymentPoints() {
        assertTrue(FleetDifficulties.shipLevelsRated());

        SkillTreeSetting.setEnabledForTests(false);

        assertFalse(FleetDifficulties.shipLevelsRated());
    }

    @Test
    void withTheSkillTreeOffSubroutinesLeaveTheGenericPoolsAndSalvageAndNpcFleetsGetNoNewTrees() {
        SkillTreeSetting.setEnabledForTests(false);

        assertFalse(Subroutine.SUPPORT.inGenericPools(mock(ItemDefinition.class)));
        assertTrue(Subroutine.SUPPORT.rollSalvage(new Random(1L), 1f).isEmpty());
        assertFalse(NpcTreeConfig.isEnabled());
    }

    private static void switchHullUpgrades(boolean on) {
        try (TestLuna luna = new TestLuna()) {
            luna.set(HullUpgradesSetting.ENABLED_FIELD_ID, on);
            HullUpgradesSetting.SWITCH.reload();
        }
    }
}
