package exiledsector.domain;

import exiledsector.ExiledSector;
import exiledsector.effectsource.ShipEffectSources;
import exiledsector.effectsource.SkillTreeEffectSource;
import exiledsector.items.drop.SkillTreeLootSource;
import exiledsector.items.ItemDefinition;
import exiledsector.items.hull.SectionItemLootSource;
import exiledsector.items.subroutine.Subroutine;
import exiledsector.fleet.FleetDifficulties;
import exiledsector.loot.LootSources;
import exiledsector.skills.SkillTreeDomain;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.skills.npc.level.NpcTreeConfig;
import exiledsector.testkit.TestLuna;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class DomainSwitchesTest {

    @Test
    void switchingTheSkillTreeOffDropsItsEffectsAndItsAndItsHullItemsLootUntilItIsSwitchedBackOn() {
        switchSkillTree(false);

        assertFalse(ShipEffectSources.all().contains(SkillTreeEffectSource.INSTANCE));
        assertFalse(LootSources.all().contains(SkillTreeLootSource.INSTANCE));
        assertFalse(LootSources.all().contains(SectionItemLootSource.INSTANCE));

        switchSkillTree(true);

        assertTrue(ShipEffectSources.all().contains(SkillTreeEffectSource.INSTANCE));
        assertTrue(LootSources.all().contains(SkillTreeLootSource.INSTANCE));
        assertTrue(LootSources.all().contains(SectionItemLootSource.INSTANCE));
    }

    @Test
    void aSwitchedOffDomainLeavesTheEnabledDomainsButStaysInstalledForItsStateHooks() {
        switchSkillTree(false);

        assertFalse(ExiledSector.enabledDomains().stream().anyMatch(SkillTreeDomain.class::isInstance));
        assertTrue(ExiledSector.domains().stream().anyMatch(SkillTreeDomain.class::isInstance));

        switchSkillTree(true);

        assertTrue(ExiledSector.enabledDomains().stream().anyMatch(SkillTreeDomain.class::isInstance));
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

    private static void switchSkillTree(boolean on) {
        try (TestLuna luna = new TestLuna()) {
            luna.set(SkillTreeSetting.ENABLED_FIELD_ID, on);
            SkillTreeSetting.SWITCH.reload();
        }
    }
}
