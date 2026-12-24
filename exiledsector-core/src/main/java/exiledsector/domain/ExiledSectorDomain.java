package exiledsector.domain;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.thoughtworks.xstream.XStream;
import exiledsector.compat.CompatTarget;
import exiledsector.effects.GrantedNodeEffects;
import exiledsector.effects.PlayerEngagementPipeline;
import exiledsector.effects.ShipEffectSource;
import exiledsector.items.crafting.material.CraftingMaterialFamily;
import exiledsector.items.crafting.material.DomainMaterial;
import exiledsector.items.ItemDataRules;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemTypeSupport;
import exiledsector.items.custody.ShipCustody;
import exiledsector.loot.FleetDifficulty;
import exiledsector.loot.LootSource;
import exiledsector.loot.LootTakenListener;
import exiledsector.loot.MarketStock;
import exiledsector.npc.grant.NpcGrantMigration;
import exiledsector.npc.grant.NpcGrantOrigin;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.WeaponMixSource;
import exiledsector.ui.cargo.ItemIconLooks;
import exiledsector.ui.inspect.CodexModifierPage;
import exiledsector.ui.inspect.CodexModifierTable;
import exiledsector.ui.refit.RefitButtonColumn;
import exiledsector.ui.refit.TooltipDresser;
import exiledsector.ui.socket.BenchModeSupport;
import exiledsector.ui.socket.BenchTray;

import java.util.List;
import java.util.Map;

public interface ExiledSectorDomain {

    String id();

    String stringsDirectory();

    default boolean enabled() {
        return true;
    }

    default List<ItemTypeSupport> itemTypes() {
        return List.of();
    }

    default void onApplicationLoad() {
    }

    default void registerSettings() {
    }

    default void reloadSettings() {
    }

    default void loadData() {
    }

    default void loadItems() {
    }

    default void addCodexEntries() {
    }

    default List<CodexModifierTable> codexModifierTables() {
        return List.of();
    }

    default List<CodexModifierPage> codexModifierPages() {
        return List.of();
    }

    default void configureXStream(XStream xstream) {
    }

    default void onNewGame() {
    }

    default void onGameLoad(boolean newGame, List<CargoAPI> savedCargoes) {
    }

    default void afterSaveRepair() {
    }

    default void afterLootListeners() {
    }

    default void afterSocketCustody() {
    }

    default void beforeGameSave() {
    }

    default void afterGameSave() {
    }

    default void onGameSaveFailed() {
    }

    default List<CompatTarget> compatTargets() {
        return List.of();
    }


    default List<BenchModeSupport> benchModes() {
        return List.of();
    }

    default List<CraftingMaterialFamily> hullCraftingBenchCraftingItems() {
        return List.of();
    }

    default List<BenchTray> hullCraftingBenchTrays() {
        return List.of();
    }

    default List<String> craftingBenchFeedstockIds() {
        return List.of();
    }

    default List<DomainMaterial> materialItems() {
        return List.of();
    }

    default List<ItemDataRules> itemDataRules() {
        return List.of();
    }

    default List<ItemIconLooks> itemIconLooks() {
        return List.of();
    }

    default List<RefitButtonColumn.ButtonSpec> refitButtons() {
        return List.of();
    }

    default List<TooltipDresser> tooltipDressers() {
        return List.of();
    }

    default Map<PlayerEngagementPipeline.Stage, PlayerEngagementPipeline.Step> engagementSteps() {
        return Map.of();
    }

    default void fleetChanged(CampaignFleetAPI fleet) {
    }

    default void memberChanged(FleetMemberAPI member, ShipVariantAPI editedVariant) {
    }

    default List<SkillTypeEffect> fitEffects(ShipSkillData shipData, HullSize hullSize) {
        return List.of();
    }

    default ShipSkillData shipRecord(FleetMemberAPI member, ShipVariantAPI variant) {
        return null;
    }

    default void describeShip(TooltipMakerAPI tooltip, HullSize hullSize, ShipAPI ship) {
    }

    default float shipDescriptionWidth() {
        return 0f;
    }

    default void refitScreenListed() {
    }

    default void playerFleetSynced() {
    }

    default List<ShipCustody> shipCustodies() {
        return List.of();
    }

    default List<ItemStore> extraItemStores() {
        return List.of();
    }


    default List<ShipEffectSource> shipEffectSources() {
        return List.of();
    }

    default List<WeaponMixSource> weaponMixSources() {
        return List.of();
    }

    default List<GrantedNodeEffects> grantedNodeEffects() {
        return List.of();
    }

    default List<NpcGrantOrigin> npcGrantOrigins() {
        return List.of();
    }

    default List<NpcGrantMigration> npcGrantMigrations() {
        return List.of();
    }

    default List<LootSource> lootSources() {
        return List.of();
    }

    default List<LootTakenListener> lootTakenListeners() {
        return List.of();
    }

    default List<FleetDifficulty> fleetDifficulties() {
        return List.of();
    }

    default List<MarketStock> marketStocks() {
        return List.of();
    }
}
