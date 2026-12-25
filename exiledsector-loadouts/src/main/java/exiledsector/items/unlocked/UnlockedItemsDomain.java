package exiledsector.items.unlocked;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.thoughtworks.xstream.XStream;
import exiledsector.compat.CompatTarget;
import exiledsector.compat.RefitFiltersCompat;
import exiledsector.domain.ExiledSectorDomain;
import exiledsector.effectsource.ShipEffectSource;
import exiledsector.items.ItemDataRules;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemTypeSupport;
import exiledsector.items.custody.ShipCustody;
import exiledsector.items.lpc.UnlockedLpcCombat;
import exiledsector.items.lpc.UnlockedLpcMixSource;
import exiledsector.items.weapon.UnlockedWeaponAffinity;
import exiledsector.items.weapon.UnlockedWeaponCombat;
import exiledsector.items.weapon.UnlockedWeaponMixSource;
import exiledsector.loot.LootSource;
import exiledsector.skills.skilleffect.damage.WeaponMixSource;
import exiledsector.ui.codex.CodexModifierPage;
import exiledsector.ui.refit.UnlockedRefitWatcher;
import exiledsector.ui.refit.TooltipDresser;
import exiledsector.ui.refit.UnlockedTooltipDresser;

import java.util.List;

public final class UnlockedItemsDomain implements ExiledSectorDomain {

    public static final String ID = "unlockedItems";
    public static final String STRIPPED_MOUNT_ALIAS = "exiledSector.StrippedWeaponMount";

    public UnlockedItemsDomain() {
        ItemStore.absorbStacksWith(UnlockedItemTokens.ABSORBER);
        ItemStore.absorbStacksWith(UnlockedItemDrops.ABSORBER);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String stringsDirectory() {
        return "data/strings/exiledSector/loadouts/";
    }

    @Override
    public boolean enabled() {
        return UnlockedItemsSettings.enabled();
    }

    @Override
    public List<ItemTypeSupport> itemTypes() {
        return UnlockedFamilies.all().stream().<ItemTypeSupport>map(UnlockedFamily::support).toList();
    }

    @Override
    public List<ShipEffectSource> shipEffectSources() {
        return List.of(UnlockedWeaponCombat.INSTANCE, UnlockedWeaponAffinity.INSTANCE, UnlockedLpcCombat.INSTANCE);
    }

    @Override
    public List<WeaponMixSource> weaponMixSources() {
        return List.of(UnlockedWeaponMixSource.INSTANCE, UnlockedLpcMixSource.INSTANCE);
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
        UnlockedFamilies.all().forEach(family -> family.itemLoader().run());
    }

    @Override
    public List<CodexModifierPage> codexModifierPages() {
        return UnlockedFamilies.all().stream().map(UnlockedFamily::codexPage).toList();
    }

    @Override
    public void configureXStream(XStream xstream) {
        xstream.alias(STRIPPED_MOUNT_ALIAS, StrippedMount.class);
    }

    @Override
    public void afterSaveRepair() {
        UnlockedRefitWatcher.register(Global.getSector());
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
        return UnlockedFamilies.all().stream().<ItemDataRules>map(UnlockedFamily::dataRules).toList();
    }

    @Override
    public List<ShipCustody> shipCustodies() {
        return List.of(UnlockedItemCustody.INSTANCE);
    }

    @Override
    public List<CompatTarget> compatTargets() {
        return List.of(RefitFiltersCompat.TARGET);
    }

    @Override
    public List<TooltipDresser> tooltipDressers() {
        return List.of(UnlockedTooltipDresser.INSTANCE);
    }
}
