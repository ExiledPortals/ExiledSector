package exiledsector.items.unlocked;

import exiledsector.ExiledSector;
import exiledsector.effectsource.ShipEffectSources;
import exiledsector.items.ItemEffects;
import exiledsector.items.ItemType;
import exiledsector.items.lpc.UnlockedLpcModifier;
import exiledsector.items.weapon.UnlockedWeaponAffinity;
import exiledsector.items.weapon.UnlockedWeaponCombat;
import exiledsector.items.weapon.UnlockedWeaponModifier;
import exiledsector.items.weapon.UnlockedWeapons;
import exiledsector.loot.LootSources;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnlockedItemsDomainTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private void switchDomain(boolean on) {
        game.luna().set(UnlockedItemsSettings.ENABLED_FIELD_ID, on);
        UnlockedItemsSettings.reload();
    }

    @Test
    void switchingTheDomainOffDropsItsDropsAndCombatListenersUntilItIsSwitchedBackOn() {
        switchDomain(false);

        assertFalse(ExiledSector.domainEnabledFor(ItemType.WEAPON));
        assertFalse(UnlockedWeapons.SUPPORT.available(game.sector()));
        assertFalse(LootSources.all().contains(UnlockedItemLootSource.INSTANCE));
        assertFalse(ShipEffectSources.all().contains(UnlockedWeaponCombat.INSTANCE));
        assertFalse(ShipEffectSources.all().contains(UnlockedWeaponAffinity.INSTANCE));

        switchDomain(true);

        assertTrue(ExiledSector.domainEnabledFor(ItemType.WEAPON));
        assertTrue(LootSources.all().contains(UnlockedItemLootSource.INSTANCE));
        assertTrue(ShipEffectSources.all().contains(UnlockedWeaponCombat.INSTANCE));
        assertTrue(ShipEffectSources.all().contains(UnlockedWeaponAffinity.INSTANCE));
    }

    @Test
    void aSwitchedOffDomainStaysInstalledSoItsCustodyAndSaveStrippingStillRun() {
        switchDomain(false);

        assertTrue(ExiledSector.domains().stream().anyMatch(UnlockedItemsDomain.class::isInstance));
        assertFalse(ExiledSector.enabledDomains().stream().anyMatch(UnlockedItemsDomain.class::isInstance));
    }

    @Test
    void itsModifierEffectsResolveFromApplicationLoadSoTheSharedModifierCatalogueCanUseThem() {
        game.settings();
        new UnlockedItemsDomain().onApplicationLoad();

        assertNotNull(ItemEffects.forType(ItemType.WEAPON).byName(UnlockedWeaponModifier.UNLOCKED_WEAPON_SOLAR_EXPLOSIONS_FLAT.name()));
        assertNotNull(ItemEffects.forType(ItemType.LPC).byName(UnlockedLpcModifier.UNLOCKED_LPC_WEAPON_DAMAGE_PERCENT.name()));
    }

    @Test
    void theDropsUnlockAtTheHullItemDefaultLevel() {
        assertEquals(1, UnlockedItemsSettings.DEFAULT_DROP_LEVEL);
        assertTrue(UnlockedItemsSettings.dropsOpen(1));
    }
}
