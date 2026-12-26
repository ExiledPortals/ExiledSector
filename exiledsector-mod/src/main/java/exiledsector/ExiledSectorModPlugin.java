package exiledsector;

import com.fs.starfarer.api.BaseModPlugin;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.thoughtworks.xstream.XStream;
import exiledsector.compat.CompatTarget;
import exiledsector.compat.OptionalApi;
import exiledsector.compat.GraphicsLibCompat;
import exiledsector.i18n.I18n;
import exiledsector.i18n.LanguageSetting;
import exiledsector.i18n.Languages;
import exiledsector.i18n.SpecLocalisation;
import exiledsector.items.drop.SalvageSiteDrops;
import exiledsector.skills.skilleffect.CsvIdList;
import exiledsector.skills.skilleffect.damage.DamageTypeMults;
import exiledsector.skills.skilleffect.EffectAliases;
import exiledsector.skills.skilleffect.aura.AuraReservations;
import exiledsector.skills.skilleffect.logistics.FleetCrewLedger;
import exiledsector.skills.skilleffect.logistics.FleetWideEffects;
import exiledsector.skills.skilleffect.logistics.PlayerFleetConditionScript;
import exiledsector.skills.skilleffect.logistics.RecoveryDModAvoidance;
import exiledsector.charts.StarChartsDomain;
import exiledsector.items.unlocked.UnlockedItemsDomain;
import exiledsector.compat.CompatChecks;
import exiledsector.domain.ExiledSectorDomain;
import exiledsector.items.drop.ItemLootListener;
import exiledsector.items.drop.ItemSalvageListener;
import exiledsector.items.drop.MarketItemStock;
import exiledsector.effectsource.ModuleHullMod;
import exiledsector.effectsource.PlayerEngagementPipeline;
import exiledsector.effectsource.ResolvedTree;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.items.drop.TechMiningItemListener;
import exiledsector.harness.Harness;
import exiledsector.items.drop.CraftingDrops;
import exiledsector.items.crafting.InfusedCraftCosts;
import exiledsector.items.crafting.ItemCraftingCosts;
import exiledsector.items.ItemDataIntegrity;
import exiledsector.items.ItemDefinitions;
import exiledsector.loot.BattleLootRates;
import exiledsector.loot.BattleLootTrigger;
import exiledsector.loot.CargoPodsLootTrigger;
import exiledsector.loot.LootScreenTrigger;
import exiledsector.items.modifier.ItemImplicits;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.ModifierIdAliases;
import exiledsector.items.name.ItemNames;
import exiledsector.items.ItemIdAliases;
import exiledsector.items.ItemSaveAliases;
import exiledsector.persistence.MovedClassAliases;
import exiledsector.items.ItemStore;
import exiledsector.items.crafting.material.MaterialItems;
import exiledsector.items.RetiredItemDefinitions;
import exiledsector.items.RetiredItems;
import exiledsector.items.custody.SavedCargo;
import exiledsector.items.custody.SocketCustody;
import exiledsector.items.custody.SocketFitRepair;
import exiledsector.items.custody.SocketLossListener;
import exiledsector.items.drop.UniqueSourceCheck;
import exiledsector.skills.npc.grant.NpcGrantInflationListener;
import exiledsector.officers.OfficerSkills;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillTreeDomain;
import exiledsector.skills.tags.ThemeTags;
import exiledsector.ui.ExiledSectorSettings;
import exiledsector.ui.bench.CraftingBenchRefitButton;
import exiledsector.ui.bench.MarketBench;
import exiledsector.ui.refit.TooltipWatcher;
import exiledsector.ui.refit.filter.PickerFilters;
import exiledsector.ui.ShownScreens;
import exiledsector.ui.cargo.LootAlertListener;
import exiledsector.ui.ships.FleetHulls;
import exiledsector.ui.util.TexturePreloader;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ExiledSectorModPlugin extends BaseModPlugin {

    public static final String LIGHT_DATA_PATH = "data/lights/exiledsector_lights.csv";
    static final String SHIP_SKILL_DATA_ALIAS = "exiledSector.ShipSkillData";
    public static final List<String> LOCALISED_HULLMODS = List.of(SkillTreeHullMod.ID, ModuleHullMod.ID);
    public static final List<ExiledSectorDomain> DOMAINS;

    static {
        ExiledSector.install(List.of(new SkillTreeDomain(), new StarChartsDomain(), new UnlockedItemsDomain()));
        DOMAINS = ExiledSector.domains();
    }

    @Override
    public void onApplicationLoad() throws Exception {
        Harness.startIfLaunched();
        loadLanguage();
        Global.getLogger(ExiledSectorModPlugin.class).info(ExiledSector.LOG_PREFIX + "Loaded");
        localiseGameText();
        DOMAINS.forEach(ExiledSectorDomain::onApplicationLoad);
        CraftingBenchRefitButton.addButton();
        ExiledSectorSettings.register(DOMAINS);
        EffectAliases.load();
        CsvIdList.loadAll();
        AuraReservations.load();
        ThemeTags.load();
        OfficerSkills.load();
        DOMAINS.forEach(ExiledSectorDomain::loadData);
        ItemIdAliases.load();
        RetiredItemDefinitions.load();
        ModifierIdAliases.load();
        ItemModifiers.load();
        ItemDefinitions.load();
        ItemImplicits.load();
        DOMAINS.forEach(ExiledSectorDomain::loadItems);
        ItemDataIntegrity.logLoaded();
        ItemCraftingCosts.load();
        InfusedCraftCosts.load();
        ItemNames.load();
        SalvageSiteDrops.load();
        BattleLootRates.load();
        CraftingDrops.load();
        UniqueSourceCheck.logUnreachableSources();
        CompatChecks.logAtStartup(compatTargets());
        GraphicsLibCompat.loadLightData(LIGHT_DATA_PATH);
        TexturePreloader.preloadAll();
        FleetHulls.preloadHullFiles();
    }

    public static List<CompatTarget> compatTargets() {
        List<CompatTarget> targets = new ArrayList<>(CompatChecks.coreTargets());
        DOMAINS.forEach(domain -> targets.addAll(domain.compatTargets()));
        return targets;
    }

    private static void loadLanguage() {
        Locale jvmLocale = Locale.getDefault();
        boolean gameRendersCjk = LanguageSetting.gameRendersCjk(jvmLocale);
        I18n.load(LanguageSetting.resolve(LanguageSetting.AUTO, jvmLocale, gameRendersCjk));
        ExiledSectorSettings.registerLanguage();
        Languages chosenLanguages = LanguageSetting.resolve(LanguageSetting.selected(), jvmLocale, gameRendersCjk);
        if (!chosenLanguages.equals(I18n.languages())) {
            I18n.load(chosenLanguages);
        }
    }

    private static void localiseGameText() {
        I18n.forGameText(() -> {
            LOCALISED_HULLMODS.forEach(SpecLocalisation::hullMod);
            MaterialItems.ids().forEach(MaterialItems::localise);
        });
    }

    @Override
    public void onAboutToLinkCodexEntries() {
        DOMAINS.forEach(ExiledSectorDomain::addCodexEntries);
    }

    @Override
    public void configureXStream(XStream xStream) {
        MovedClassAliases.register(xStream);
        ItemSaveAliases.register(xStream);
        DOMAINS.forEach(domain -> domain.configureXStream(xStream));
        xStream.alias(SHIP_SKILL_DATA_ALIAS, ShipSkillData.class);
        ShipSkillData.SAVED_FIELD_NAMES.forEach((fieldName, savedName) -> xStream.aliasField(savedName, ShipSkillData.class, fieldName));
    }

    @Override
    public void onNewGame() {
        DOMAINS.forEach(ExiledSectorDomain::onNewGame);
    }

    @Override
    public void onGameLoad(boolean newGame) {
        SectorAPI sector = Global.getSector();
        ResolvedTree.clearCache();
        OptionalApi.resetAll();
        DamageTypeMults.releaseCarrier();
        FleetCrewLedger.discardPending();
        List<CargoAPI> savedCargoes = SavedCargo.cargoes(sector);
        DOMAINS.forEach(domain -> domain.onGameLoad(newGame, savedCargoes));
        ItemStore.get().freezeNames();
        RetiredItems.removeFrom(sector, savedCargoes);
        ShipSkillDataManager.removeBlankRecords();
        FleetWideEffects.markPhaseFieldStale();
        sector.addTransientScript(new PlayerFleetConditionScript());
        DOMAINS.forEach(ExiledSectorDomain::afterSaveRepair);
        sector.getListenerManager().addListener(new SocketLossListener(), true);
        ItemLootListener itemLootListener = new ItemLootListener();
        sector.addTransientListener(itemLootListener);
        sector.getListenerManager().addListener(itemLootListener, true);
        sector.addTransientListener(new BattleLootTrigger());
        sector.addTransientListener(new CargoPodsLootTrigger());
        sector.getListenerManager().addListener(new LootScreenTrigger(), true);
        sector.addTransientListener(PlayerEngagementPipeline.create(itemLootListener));
        sector.getListenerManager().addListener(new ItemSalvageListener(), true);
        sector.getListenerManager().addListener(new TechMiningItemListener(), true);
        sector.getListenerManager().addListener(new LootAlertListener(), true);
        sector.getListenerManager().addListener(new MarketItemStock(), true);
        MarketItemStock.unlistHeld(sector);
        sector.getListenerManager().addListener(new NpcGrantInflationListener(), true);
        MarketBench.install(sector);
        PickerFilters.register(sector);
        TooltipWatcher.register(sector);
        RecoveryDModAvoidance.install(sector);
        DOMAINS.forEach(ExiledSectorDomain::afterLootListeners);
        SocketFitRepair.run();
        SocketCustody.reconcile();
        DOMAINS.forEach(ExiledSectorDomain::afterSocketCustody);
        ShownScreens.clear();
        Harness.runIfLaunched(sector);
    }

    @Override
    public void beforeGameSave() {
        MarketBench.beforeGameSave();
        DOMAINS.forEach(ExiledSectorDomain::beforeGameSave);
    }

    @Override
    public void afterGameSave() {
        DOMAINS.forEach(ExiledSectorDomain::afterGameSave);
    }

    @Override
    public void onGameSaveFailed() {
        DOMAINS.forEach(ExiledSectorDomain::onGameSaveFailed);
    }
}
