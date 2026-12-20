package exiledsector.items.unlocked;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.thoughtworks.xstream.XStream;
import exiledsector.compat.CompatTarget;
import exiledsector.compat.RefitFiltersCompat;
import exiledsector.domain.ExiledSectorDomain;
import exiledsector.effects.ShipEffectSource;
import exiledsector.items.ItemDataRules;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemTypeSupport;
import exiledsector.items.custody.ShipCustody;
import exiledsector.items.lpc.LpcModifierCodex;
import exiledsector.items.lpc.UnlockedLpcCombat;
import exiledsector.items.lpc.UnlockedLpcDrops;
import exiledsector.items.lpc.UnlockedLpcDataRules;
import exiledsector.items.lpc.UnlockedLpcSupport;
import exiledsector.items.lpc.UnlockedLpcs;
import exiledsector.items.weapon.UnlockedWeaponAffinity;
import exiledsector.items.weapon.UnlockedWeaponCombat;
import exiledsector.items.weapon.UnlockedWeaponDataRules;
import exiledsector.items.weapon.UnlockedWeaponDrops;
import exiledsector.items.weapon.UnlockedWeaponSupport;
import exiledsector.items.weapon.UnlockedWeapons;
import exiledsector.items.weapon.WeaponModifierCodex;
import exiledsector.loot.LootSource;
import exiledsector.ui.inspect.CodexModifierPage;
import exiledsector.ui.refit.UnlockedRefitWatcher;
import exiledsector.ui.refit.UnlockedTooltipWatcher;

import java.util.List;

public final class UnlockedItemsDomain implements ExiledSectorDomain {

    public static final String ID = "unlockedItems";
    public static final String STRIPPED_MOUNT_ALIAS = "exiledSector.StrippedWeaponMount";

    public UnlockedItemsDomain() {
        ItemStore.absorbStacksWith(UnlockedItemTokens.ABSORBER);
        ItemStore.absorbStacksWith(UnlockedWeaponDrops.ABSORBER);
        ItemStore.absorbStacksWith(UnlockedLpcDrops.ABSORBER);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public boolean enabled() {
        return UnlockedItemsSettings.enabled();
    }

    @Override
    public List<ItemTypeSupport> itemTypes() {
        return List.of(UnlockedWeaponSupport.INSTANCE, UnlockedLpcSupport.INSTANCE);
    }

    @Override
    public List<ShipEffectSource> shipEffectSources() {
        return List.of(UnlockedWeaponCombat.INSTANCE, UnlockedWeaponAffinity.INSTANCE, UnlockedLpcCombat.INSTANCE);
    }

    @Override
    public List<LootSource> lootSources() {
        return List.of(UnlockedItemLootSource.INSTANCE);
    }

    @Override
    public void onApplicationLoad() {
        UnlockedItems.onApplicationLoad();
    }

    @Override
    public void registerSettings() {
        UnlockedItemsSettings.register();
    }

    @Override
    public void reloadSettings() {
        UnlockedItemsSettings.reload();
    }

    @Override
    public void loadItems() {
        UnlockedWeapons.loadItems();
        UnlockedLpcs.loadItems();
    }

    @Override
    public List<CodexModifierPage> codexModifierPages() {
        return List.of(WeaponModifierCodex.PAGE, LpcModifierCodex.PAGE);
    }

    @Override
    public void configureXStream(XStream xstream) {
        xstream.alias(STRIPPED_MOUNT_ALIAS, StrippedMount.class);
    }

    @Override
    public void afterSaveRepair() {
        UnlockedRefitWatcher.register(Global.getSector());
        UnlockedTooltipWatcher.register(Global.getSector());
    }

    @Override
    public void onGameLoad(boolean newGame, List<CargoAPI> savedCargoes) {
        UnlockedItems.onGameLoad();
    }

    @Override
    public void afterSocketCustody() {
        UnlockedItems.rebuildOwned();
    }

    @Override
    public void beforeGameSave() {
        UnlockedItems.beforeGameSave();
    }

    @Override
    public void afterGameSave() {
        UnlockedItems.afterGameSave();
    }

    @Override
    public void onGameSaveFailed() {
        UnlockedItems.afterGameSave();
    }

    @Override
    public List<ItemDataRules> itemDataRules() {
        return List.of(UnlockedWeaponDataRules.INSTANCE, UnlockedLpcDataRules.INSTANCE);
    }

    @Override
    public List<ShipCustody> shipCustodies() {
        return List.of(UnlockedItemCustody.INSTANCE);
    }

    @Override
    public List<CompatTarget> compatTargets() {
        return List.of(RefitFiltersCompat.TARGET);
    }
}
