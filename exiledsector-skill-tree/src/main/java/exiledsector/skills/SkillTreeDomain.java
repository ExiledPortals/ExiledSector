package exiledsector.skills;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.thoughtworks.xstream.XStream;
import exiledsector.ExiledSector;
import exiledsector.PlayerFleet;
import exiledsector.compat.AbyssSingularity;
import exiledsector.compat.CompatTarget;
import exiledsector.compat.EmergentThreatsCompat;
import exiledsector.compat.IxBattlegroupCompat;
import exiledsector.compat.LostSectorCompat;
import exiledsector.compat.LostSectorUnlocks;
import exiledsector.compat.MagicLibCompat;
import exiledsector.compat.MoreHullModsCompat;
import exiledsector.compat.NexerelinCompat;
import exiledsector.compat.NightcrossCompat;
import exiledsector.compat.NightcrossUnlocks;
import exiledsector.compat.RandomAssortmentCompat;
import exiledsector.compat.SymbioticVoidCreaturesCompat;
import exiledsector.compat.TaniaCompat;
import exiledsector.domain.ExiledSectorDomain;
import exiledsector.skills.npc.grant.NpcGrantOrigin;
import exiledsector.items.anchor.AlphaSiteOmegaCache;
import exiledsector.skills.progression.CombatXpAward;
import exiledsector.items.anchor.GateRewardAnchors;
import exiledsector.effectsource.module.ModuleTrees;
import exiledsector.items.anchor.HyperNavBeaconGrant;
import exiledsector.items.schematic.SkillTreeSchematicLootSource;
import exiledsector.effectsource.NpcBonusScale;
import exiledsector.effectsource.NpcFleetDialogListener;
import exiledsector.skills.npc.fleet.NpcFleetInflationListener;
import exiledsector.effectsource.NpcFleetSweepScript;
import exiledsector.skills.npc.fleet.NpcEliteFleetListener;
import exiledsector.effectsource.phantom.PhantomConflictWatch;
import exiledsector.effectsource.phantom.PhantomHullMods;
import exiledsector.effectsource.PlayerEngagementPipeline;
import exiledsector.effectsource.PlayerTreePower;
import exiledsector.effectsource.ShipTreeSync;
import exiledsector.effectsource.SkillConflictWarningHullMod;
import exiledsector.effectsource.ShipEffectSource;
import exiledsector.effectsource.GrantedNodeEffects;
import exiledsector.effectsource.SkillTreeEffectSource;
import exiledsector.effectsource.SkillTreeGrantedNodeEffects;
import exiledsector.effectsource.SkillTreeInstaller;
import exiledsector.items.drop.SkillTreeLootSource;
import exiledsector.skills.template.TemplateDockingRetry;
import exiledsector.i18n.I18n;
import exiledsector.i18n.SpecLocalisation;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemVolumes;
import exiledsector.items.drop.HullItemDropSetting;
import exiledsector.items.drop.MarketHullItemRemoval;
import exiledsector.items.doctrine.DoctrineArchive;
import exiledsector.items.hull.SectionItem;
import exiledsector.items.hull.HullItemDataRules;
import exiledsector.items.hull.SectionItemLootSource;
import exiledsector.items.hull.RetiredHullUpgrades;
import exiledsector.items.schematic.MasterSchematicActivation;
import exiledsector.items.schematic.MasterSchematicSetting;
import exiledsector.items.custody.CargoRefund;
import exiledsector.items.doctrine.ConvertedAnchorRelease;
import exiledsector.items.anchor.SocketedAnchorRelease;
import exiledsector.items.doctrine.DoctrineArchives;
import exiledsector.items.doctrine.DoctrineOverrides;
import exiledsector.items.anchor.FactionlessAnchors;
import exiledsector.items.anchor.HeldAnchorFinds;
import exiledsector.items.blueprint.NodeBlueprintStock;
import exiledsector.items.ItemDataRules;
import exiledsector.items.ItemTypeSupport;
import exiledsector.items.subroutine.ModspecCaches;
import exiledsector.items.subroutine.RadiusUniques;
import exiledsector.items.subroutine.RootConduits;
import exiledsector.items.subroutine.NodeGrantLinks;
import exiledsector.items.subroutine.NodeGrantStatus;
import exiledsector.items.drop.NpcItems;
import exiledsector.items.schematic.MasterSchematic;
import exiledsector.items.custody.ShipCustody;
import exiledsector.items.custody.SocketCustody;
import exiledsector.items.subroutine.Subroutine;
import exiledsector.items.subroutine.SubroutineDataRules;
import exiledsector.items.subroutine.SubroutineImplicits;
import exiledsector.items.custody.TreeSocketCustody;
import exiledsector.items.subroutine.UniqueSubroutineRadii;
import exiledsector.items.anchor.WormholeAnchor;
import exiledsector.items.anchor.WormholeAnchorDataRules;
import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.items.anchor.WormholeAnchorLinks;
import exiledsector.fleet.FleetDifficulty;
import exiledsector.loot.LootSource;
import exiledsector.loot.LootTakenListener;
import exiledsector.loot.MarketStock;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.persistence.SkillTreeTemplateStore;
import exiledsector.skills.link.TreeLinkCustody;
import exiledsector.skills.link.TreeLinks;
import exiledsector.skills.npc.elite.NpcEliteAuraTable;
import exiledsector.skills.npc.identity.NpcConvertedHangar;
import exiledsector.skills.npc.elite.NpcEliteShips;
import exiledsector.skills.npc.audit.NpcFleetAudits;
import exiledsector.skills.npc.faction.NpcFactionTech;
import exiledsector.skills.npc.faction.NpcFactionVolumes;
import exiledsector.skills.npc.faction.NpcVolumeGrants;
import exiledsector.skills.npc.flux.NpcFluxBalance;
import exiledsector.skills.npc.inflate.NpcFleetInflater;
import exiledsector.skills.npc.inflate.NpcInflaterAdoption;
import exiledsector.skills.npc.inflate.NpcInflaterPlugin;
import exiledsector.skills.npc.plan.NpcBuildPlans;
import exiledsector.skills.npc.plan.NpcBuildarounds;
import exiledsector.skills.npc.plan.NpcShipBuilds;
import exiledsector.skills.npc.plan.NpcSlots;
import exiledsector.skills.npc.scoring.NpcFocus;
import exiledsector.skills.npc.level.NpcFleetRules;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.splash.NpcSplashes;
import exiledsector.skills.npc.scoring.NpcSynergies;
import exiledsector.skills.npc.elitefleet.NpcEliteFleets;
import exiledsector.skills.npc.elitefleet.NpcElitePlans;
import exiledsector.skills.npc.weapon.NpcAxisTags;
import exiledsector.skills.npc.weapon.NpcJobs;
import exiledsector.skills.npc.weapon.NpcWeaponCaps;
import exiledsector.skills.npc.weapon.NpcWeaponOverrides;
import exiledsector.skills.radius.NodeRadii;
import exiledsector.skills.tags.VolumeToggles;
import exiledsector.skills.unlock.GateBattleListener;
import exiledsector.skills.unlock.NodeGates;
import exiledsector.skills.unlock.OmegaAnchorAcquisition;
import exiledsector.ui.SkillTreeRefitButton;
import exiledsector.ui.SkillTreeSettings;
import exiledsector.ui.TreeCameraMemory;
import exiledsector.ui.cargo.ItemIconLooks;
import exiledsector.ui.cargo.SkillTreeIconLooks;
import exiledsector.ui.decoration.TreeFactionColours;
import exiledsector.ui.decoration.TreeFleetFactions;
import exiledsector.ui.codex.ItemCodex;
import exiledsector.ui.inspect.NpcTreeInspectInput;
import exiledsector.ui.inspect.ShipTreeSummaryRenderer;
import exiledsector.ui.codex.SkillTreeCodexListener;
import exiledsector.ui.refit.PhantomHullModRefitHider;
import exiledsector.ui.refit.RefitButtonColumn;
import exiledsector.ui.cargo.SectionIconLooks;
import exiledsector.ui.codex.ItemCodexLink;
import exiledsector.skills.hullmod.LearnedPhantomConflicts;
import exiledsector.skills.integration.IntegrationCostSetting;
import exiledsector.skills.integration.IntegrationHoldSetting;
import exiledsector.skills.integration.NodeIntegration;
import exiledsector.skills.allocation.AllocatedSkillEffects;
import exiledsector.skills.shiptree.NodeReplacements;
import exiledsector.skills.shiptree.OptionRenames;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTreeRepairs;
import exiledsector.skills.shiptree.SkillDataResolver;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

public final class SkillTreeDomain implements ExiledSectorDomain {

    public static final String ID = "skillTree";
    public static final List<String> LOCALISED_HULLMODS = List.of(SkillConflictWarningHullMod.ID);
    static final String NPC_FLEET_INFLATER_ALIAS = "ExiledSectorNpcFleetInflater";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String stringsDirectory() {
        return "data/strings/exiledSector/skillTree/";
    }

    public SkillTreeDomain() {
        ItemStore.absorbStacksWith(MasterSchematic.STACK_ABSORBER);
    }

    @Override
    public boolean enabled() {
        return SkillTreeSetting.enabled();
    }

    @Override
    public List<ShipEffectSource> shipEffectSources() {
        return List.of(SkillTreeEffectSource.INSTANCE);
    }

    @Override
    public List<GrantedNodeEffects> grantedNodeEffects() {
        return List.of(SkillTreeGrantedNodeEffects.INSTANCE);
    }

    @Override
    public List<LootSource> lootSources() {
        return List.of(SkillTreeLootSource.INSTANCE, SkillTreeSchematicLootSource.INSTANCE, SectionItemLootSource.INSTANCE);
    }

    @Override
    public List<LootTakenListener> lootTakenListeners() {
        return List.of(new OmegaAnchorAcquisition());
    }

    @Override
    public List<FleetDifficulty> fleetDifficulties() {
        return List.of(SkillTreeLootSource.INSTANCE);
    }

    @Override
    public List<MarketStock> marketStocks() {
        return List.of(SkillTreeLootSource.INSTANCE);
    }

    @Override
    public List<NpcGrantOrigin> npcGrantOrigins() {
        List<NpcGrantOrigin> origins = new ArrayList<>(NpcVolumeGrants.origins());
        origins.add(NpcEliteShips.ORIGIN);
        return origins;
    }

    @Override
    public void onApplicationLoad() {
        ItemVolumes.bind(VolumeToggles.ITEM_VOLUMES);
        I18n.forGameText(() -> LOCALISED_HULLMODS.forEach(SpecLocalisation::hullMod));
        SkillTreeRefitButton.addButton();
        MasterSchematic.onChange(PlayerTreePower::invalidate);
        MasterSchematic.requiredWhen(MasterSchematicSetting::required);
    }

    @Override
    public void registerSettings() {
        SkillTreeSettings.register();
    }

    @Override
    public void reloadSettings() {
        SkillTreeSetting.reloadSettings();
        IntegrationCostSetting.reloadSettings();
        IntegrationHoldSetting.reloadSettings();
        HullItemDropSetting.reloadSettings();
        MasterSchematicSetting.reloadSettings();
    }

    @Override
    public void loadData() {
        NodeRadii.load();
        SkillTree.load();
        SkillTree.applyDisabledVolumes(VolumeToggles.disabledVolumes());
        PhantomHullMods.install(phantomHullModIds());
        LearnedPhantomConflicts.load();
        NpcFactionVolumes.load();
        NpcFactionTech.load();
        TreeFleetFactions.load();
        TreeFactionColours.publish();
        NpcFocus.load();
        NpcNodeTags.load();
        NpcSynergies.load();
        NpcRoles.load();
        NpcElitePlans.load();
        NpcConvertedHangar.load();
        NpcEliteAuraTable.load();
        NpcFleetRules.load();
        NpcJobs.load();
        NpcAxisTags.load();
        NpcWeaponOverrides.load();
        NpcWeaponCaps.load();
        NpcShipBuilds.load();
        NpcBuildarounds.load();
        NpcSlots.load();
        NpcBuildPlans.load();
        NpcSplashes.load();
        NodeReplacements.load();
        NodeGates.load();
    }

    @Override
    public void loadItems() {
        SubroutineImplicits.load();
        WormholeAnchorDefinitions.load();
        FactionlessAnchors.load();
        WormholeAnchorLinks.install();
        DoctrineArchives.load();
        ModspecCaches.load();
        RootConduits.registerDrops();
        UniqueSubroutineRadii.load();
        NodeGrantLinks.install();
    }

    @Override
    public void addCodexEntries() {
        ItemCodex.addEntries();
        ItemCodexLink.register(ItemCodex.LINK);
    }

    @Override
    public void configureXStream(XStream xstream) {
        xstream.alias(NPC_FLEET_INFLATER_ALIAS, NpcFleetInflater.class);
        RetiredHullUpgrades.configureXStream(xstream);
    }

    @Override
    public void onGameLoad(boolean newGame, List<CargoAPI> savedCargoes) {
        SkillTree.applyDisabledVolumes(VolumeToggles.disabledVolumes());
        SkillDataResolver.clearCache();
        TreeLinks.gameLoaded();
        ModuleTrees.clearCache();
        DoctrineOverrides.clearCache();
        RadiusUniques.clearCache();
        NodeGrantLinks.refresh();
        NodeGrantStatus.forgetAll();
        PhantomConflictWatch.clearPendingReverts();
        TreeCameraMemory.forgetAll();
        NpcBonusScale.invalidate();
        NpcItems.clearCache();
        NpcFluxBalance.forgetPendingFits();
        RetiredHullUpgrades.retireOnce(Global.getSector(), ShipSkillDataManager.all());
        SocketedAnchorRelease.releaseOnce(Global.getSector(), ShipSkillDataManager.all());
        ConvertedAnchorRelease.releaseOnce(Global.getSector(), ShipSkillDataManager.all());
        HeldAnchorFinds.recordOnce(Global.getSector(), ShipSkillDataManager.all(), SocketCustody.ownedShipIds());
        MarketHullItemRemoval.removeOnce(Global.getSector());
        MasterSchematicActivation.sync(Global.getSector());
    }

    @Override
    public void onNewGame() {
        NpcEliteFleets.markDecidedFromStart(Global.getSector());
        NpcFleetAudits.markAuditedFromStart(Global.getSector());
        NpcInflaterPlugin.register(Global.getSector());
    }

    @Override
    public void afterSaveRepair() {
        OptionRenames.applyAll(ShipSkillDataManager.all().values());
        forgetUnknownNodes();
        SkillTreeTemplateStore.reload();
        SkillTreeTemplateStore.moveSavedTemplatesToFile();
        SkillTreeTemplateStore.pruneAssignmentsOfShipsGone(SocketCustody.ownedShipIds());
        SectorAPI sector = Global.getSector();
        sector.addTransientScript(new SkillTreeInstaller());
        NpcFleetSweepScript npcFleetSweep = new NpcFleetSweepScript();
        sector.addTransientScript(npcFleetSweep);
        sector.addTransientListener(new NpcFleetDialogListener(npcFleetSweep));
        NpcEliteFleets.markOlderFleetsDecided(sector);
        NpcFleetAudits.markOlderFleetsAudited(sector);
        NpcEliteFleetListener.register(sector);
        NpcInflaterPlugin.register(sector);
        NpcInflaterAdoption.adoptAll(sector);
        sector.getListenerManager().addListener(new NpcFleetInflationListener(), true);
        sector.getListenerManager().addListener(new NpcTreeInspectInput(), true);
        sector.getListenerManager().addListener(new SkillTreeCodexListener(), true);
        sector.getListenerManager().addListener(new PhantomHullModRefitHider(), true);
        sector.getListenerManager().addListener(new TemplateDockingRetry(), true);
    }

    @Override
    public void afterLootListeners() {
        SectorAPI sector = Global.getSector();
        sector.addTransientListener(new GateBattleListener());
        sector.getListenerManager().addListener(new AlphaSiteOmegaCache(), true);
        sector.getListenerManager().addListener(new NodeBlueprintStock(), true);
        NodeBlueprintStock.unlistHeld(sector);
        if (LostSectorCompat.isModEnabled()) {
            sector.getListenerManager().addListener(new LostSectorUnlocks.LocationListener(), true);
        }
        if (RandomAssortmentCompat.isModEnabled()) {
            AbyssSingularity.checkSaveOnLoad(sector);
        }
        if (NightcrossCompat.isModEnabled()) {
            NightcrossUnlocks.checkSaveOnLoad(sector);
            sector.getListenerManager().addListener(new NightcrossUnlocks.DiscoveryListener(), true);
        }
    }

    @Override
    public void afterSocketCustody() {
        WormholeAnchorLinks.refresh();
        SectorAPI sector = Global.getSector();
        if (sector == null) {
            return;
        }
        GateRewardAnchors.markOpenGatesGrantedOnce(sector);
        sector.getListenerManager().addListener(new GateRewardAnchors(), true);
        GateRewardAnchors.grantMissed(sector);
        sector.getListenerManager().addListener(new HyperNavBeaconGrant(), true);
        HyperNavBeaconGrant.grantOnce(sector);
        PlayerTreePower.logNpcScaling();
    }

    @Override
    public List<ItemTypeSupport> itemTypes() {
        return List.of(Subroutine.SUPPORT, DoctrineArchive.SUPPORT, SectionItem.SUPPORT, WormholeAnchor.SUPPORT);
    }

    @Override
    public List<ItemDataRules> itemDataRules() {
        return List.of(SubroutineDataRules.INSTANCE, WormholeAnchorDataRules.INSTANCE, HullItemDataRules.INSTANCE);
    }

    @Override
    public List<ItemIconLooks> itemIconLooks() {
        return List.of(SkillTreeIconLooks.INSTANCE, SectionIconLooks.INSTANCE);
    }

    @Override
    public List<RefitButtonColumn.ButtonSpec> refitButtons() {
        return List.of(SkillTreeRefitButton.COLUMN_BUTTON);
    }

    @Override
    public Map<PlayerEngagementPipeline.Stage, PlayerEngagementPipeline.Step> engagementSteps() {
        return Map.of(PlayerEngagementPipeline.Stage.SYNC_TREES, engagement -> ShipTreeSync.afterPlayerEngagement(PlayerFleet.orNull()),
                PlayerEngagementPipeline.Stage.AWARD_XP, CombatXpAward::award);
    }

    @Override
    public void fleetChanged(CampaignFleetAPI fleet) {
        ShipTreeSync.fleetChanged(fleet);
    }

    @Override
    public void memberChanged(FleetMemberAPI member, ShipVariantAPI editedVariant) {
        ShipTreeSync.memberChanged(member, editedVariant);
    }

    @Override
    public List<SkillTypeEffect> fitEffects(ShipSkillData shipData, HullSize hullSize) {
        if (!MasterSchematic.treeOpen(shipData)) {
            return List.of();
        }
        return AllocatedSkillEffects.withoutSectionItems(shipData, hullSize);
    }

    @Override
    public ShipSkillData shipRecord(FleetMemberAPI member, ShipVariantAPI variant) {
        ShipSkillData npcRecord = SkillDataResolver.npcRecord(variant);
        return npcRecord != null ? npcRecord : TreeLinks.linkedRecord(member, variant);
    }

    @Override
    public void describeShip(TooltipMakerAPI tooltip, HullSize hullSize, ShipAPI ship) {
        ShipTreeSummaryRenderer.renderForCoreHullMod(tooltip, hullSize, ship);
    }

    @Override
    public float shipDescriptionWidth() {
        return ShipTreeSummaryRenderer.HULL_MOD_TOOLTIP_WIDTH;
    }

    @Override
    public void refitScreenListed() {
        PhantomHullModRefitHider.requestRefresh();
    }

    @Override
    public void playerFleetSynced() {
        TreeLinks.playerFleetSynced();
        ShipTreeSync.requestPlayerFleetSync();
    }

    @Override
    public List<ShipCustody> shipCustodies() {
        return List.of(TreeSocketCustody.INSTANCE, TreeLinkCustody.INSTANCE);
    }

    @Override
    public List<CompatTarget> compatTargets() {
        return List.of(LostSectorCompat.TARGET, MagicLibCompat.TARGET, NightcrossCompat.TARGET, TaniaCompat.TARGET,
                NexerelinCompat.TARGET, SymbioticVoidCreaturesCompat.TARGET, MoreHullModsCompat.TARGET,
                EmergentThreatsCompat.TARGET, IxBattlegroupCompat.TARGET);
    }

    private static Set<String> phantomHullModIds() {
        Set<String> ids = new LinkedHashSet<>();
        for (SkillType type : SkillTree.getAllTypes().values()) {
            ids.addAll(type.getPhantomHullModIds());
        }
        return ids;
    }

    private static void forgetUnknownNodes() {
        if (!SkillTree.isLoadedCompletely()) {
            Global.getLogger(SkillTreeDomain.class).warn(ExiledSector.LOG_PREFIX + "The skill tree did not load completely, so saved allocations were left as they are.");
            return;
        }
        ShipTreeRepairs.replaceRemovedNodes(SkillTree.getDeclaredNodes(), NodeReplacements.all());
        ShipTreeRepairs.forgetUnknownNodes(SkillTree.getAllNodes(), SkillTree.getDeclaredNodes(), SkillTree.getAllTypes(),
                new OwnedShips(), CargoRefund::refundToPlayer, NodeIntegration::refundStoryPoints);
    }

    private static final class OwnedShips implements Predicate<String> {

        private Set<String> ownedShipIds;

        @Override
        public boolean test(String shipId) {
            if (ownedShipIds == null) {
                ownedShipIds = SocketCustody.ownedShipIds();
            }
            return ownedShipIds.contains(shipId);
        }
    }
}
