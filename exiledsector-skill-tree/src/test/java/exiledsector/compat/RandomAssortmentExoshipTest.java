package exiledsector.compat;

import assortment_of_things.exotech.ExoData;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemType;
import exiledsector.items.ItemUnlock;
import exiledsector.items.TestItemDefinition;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.skills.unlock.SkillTypeUnlockStatus;
import exiledsector.skills.unlock.UnlockCondition;
import exiledsector.skills.unlock.UnlockConditionType;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RandomAssortmentExoshipTest {

    private static final String RAT_EXO_DATA_MEMORY_KEY = "$rat_exo_data";
    private static final SkillType EXOSHIP = TestTrees.type("exoship", "Exoship", SkillTier.WORMHOLE_EXIT)
            .unlockConditions(List.of(UnlockCondition.modGate(UnlockConditionType.RAT_PLAYER_EXOSHIP)))
            .build();
    private static final ItemDefinition BEACON_ANCHOR = TestItemDefinition.definition("wormhole_anchor_exotech")
            .name("Hyper-Nav Beacon").rarity(10f).unlock(ItemUnlock.RAT_PLAYER_EXOSHIP.id()).type(ItemType.WORMHOLE_ANCHOR).build();

    @RegisterExtension
    final TestGame game = new TestGame();

    private SettingsAPI settings;
    private MemoryAPI sectorMemory;
    private ExoData exoData;

    @BeforeEach
    void setUp() {
        settings = game.settings();
        game.enableMods(RandomAssortmentCompat.MOD_ID);
        sectorMemory = mock(MemoryAPI.class);
        exoData = new ExoData();
        when(sectorMemory.get(RAT_EXO_DATA_MEMORY_KEY)).thenReturn(exoData);
        when(game.sector().getMemoryWithoutUpdate()).thenReturn(sectorMemory);
    }

    @Test
    void theExoshipStaysAnUnidentifiedSensorGhostUntilThePlayerHasTheirOwnExoship() {
        assertFalse(RandomAssortmentCompat.exoshipConfirmedRecovered());
        assertTrue(SkillTypeUnlockStatus.isLocked(EXOSHIP, null));
        assertTrue(SkillTypeUnlockStatus.isHidden(EXOSHIP, null));
    }

    @Test
    void finishingTheRecoveryUnlocksTheExoship() {
        exoData.setRecoveredExoship(true);

        assertTrue(RandomAssortmentCompat.exoshipConfirmedRecovered());
        assertFalse(SkillTypeUnlockStatus.isLocked(EXOSHIP, null));
    }

    @Test
    void owningAnExoshipEntityAlsoUnlocksTheExoship() {
        exoData.setPlayerExoship(mock(SectorEntityToken.class));

        assertTrue(RandomAssortmentCompat.exoshipConfirmedRecovered());
        assertFalse(SkillTypeUnlockStatus.isLocked(EXOSHIP, null));
    }

    @Test
    void aSaveWhereRatHasNotStartedItsExotechDataKeepsTheExoshipLocked() {
        when(sectorMemory.get(RAT_EXO_DATA_MEMORY_KEY)).thenReturn(null);

        assertTrue(SkillTypeUnlockStatus.isLocked(EXOSHIP, null));
    }

    @Test
    void withoutRatInstalledTheExoshipIsNeverGated() {
        when(game.modManager().isModEnabled(RandomAssortmentCompat.MOD_ID)).thenReturn(false);

        assertFalse(SkillTypeUnlockStatus.isLocked(EXOSHIP, null));
    }

    @Test
    void ifRatChangesItsExotechDataTheExoshipStaysLockedAndTheCompatCheckSaysWhy() {
        when(settings.getScriptClassLoader()).thenReturn(new ClassLoader(null) {
        });

        assertFalse(RandomAssortmentCompat.exoshipConfirmedRecovered());
        assertTrue(SkillTypeUnlockStatus.isLocked(EXOSHIP, null));
        RandomAssortmentCompat.clearCachedLookups();
        assertTrue(RandomAssortmentCompat.missingFeatures().stream().anyMatch(feature -> feature.contains("ExoData")));
    }

    @Test
    void theGameStateOverrideAlsoUnlocksTheExoship() {
        game.luna().set("exiledSector", "exiledSector_disableMemoryFlagUnlock", true);

        assertFalse(SkillTypeUnlockStatus.isLocked(EXOSHIP, null));
    }

    @Test
    void theBeaconAnchorUnlockFailsClosedAndLatchesNothingWhenRatCannotBeRead() {
        when(settings.getScriptClassLoader()).thenReturn(new ClassLoader(null) {
        });
        exoData.setRecoveredExoship(true);

        assertFalse(ItemUnlock.unlockConditionMet(BEACON_ANCHOR, Global.getSector()));
        verify(sectorMemory, never()).set(anyString(), any());
        assertFalse(RandomAssortmentCompat.exoshipConfirmedRecovered());
    }

    @Test
    void theBeaconAnchorUnlocksAndLatchesOnceRatReportsTheExoship() {
        assertFalse(ItemUnlock.unlockConditionMet(BEACON_ANCHOR, Global.getSector()));
        exoData.setRecoveredExoship(true);

        assertTrue(ItemUnlock.unlockConditionMet(BEACON_ANCHOR, Global.getSector()));
        verify(sectorMemory).set("$exiledSector_socketUnlock_" + ItemUnlock.RAT_PLAYER_EXOSHIP.id(), true);
    }

    @Test
    void theGameStateOverrideWakesTheBeaconAnchorWithoutLatchingOrCountingAsRecovery() {
        game.luna().set("exiledSector", "exiledSector_disableMemoryFlagUnlock", true);

        assertTrue(ItemUnlock.unlockConditionMet(BEACON_ANCHOR, Global.getSector()));
        assertFalse(ItemUnlock.unlockConditionReached(BEACON_ANCHOR, Global.getSector()));
        verify(sectorMemory, never()).set(anyString(), any());
    }

    @Test
    void aOneOffFailureInsideRatKeepsTheExoshipLockedForThatCheckOnlyAndTheNextCheckReadsRatAgain() {
        when(sectorMemory.get(RAT_EXO_DATA_MEMORY_KEY)).thenThrow(new IllegalStateException("save still loading")).thenReturn(exoData);
        exoData.setRecoveredExoship(true);

        assertFalse(RandomAssortmentCompat.exoshipConfirmedRecovered());
        assertTrue(RandomAssortmentCompat.exoshipConfirmedRecovered());
    }
}
