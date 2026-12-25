package exiledsector.effectsource;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.ExiledSector;
import exiledsector.OwnedVariants;
import exiledsector.PlayerFleet;
import exiledsector.effectsource.phantom.PhantomConflictWatch;
import exiledsector.effectsource.phantom.PhantomInstallSync;
import exiledsector.persistence.ShipRecords;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.hullmod.InstalledHullMods;
import exiledsector.skills.ResearchStationAccess;
import exiledsector.skills.shiptree.ResearchStationNodes;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.shiptree.FreeAllocations;
import exiledsector.skills.shiptree.SkillDataResolver;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.skills.link.TreeLinks;
import exiledsector.skills.npc.level.NpcLevelCaps;
import exiledsector.skills.npc.officer.NpcOfficers;
import exiledsector.skills.npc.record.NpcTreeTag;
import exiledsector.skills.tags.SkillTags;
import exiledsector.skills.template.TemplateLevelUp;
import exiledsector.ui.refit.ShipEditSession;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.skills.progression.ShipLevelSystem;
import exiledsector.items.drop.NpcItems;
import exiledsector.items.schematic.MasterSchematic;
import org.apache.log4j.Logger;
import exiledsector.effectsource.module.ModuleHullModCopies;
import exiledsector.effectsource.module.ModuleTrees;
import exiledsector.items.doctrine.DoctrineRevertRelease;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ShipTreeSync {

    private static boolean playerFleetSyncRequested;

    private ShipTreeSync() {
    }

    public static void requestPlayerFleetSync() {
        playerFleetSyncRequested = true;
    }

    static boolean takePlayerFleetSyncRequest() {
        boolean requested = playerFleetSyncRequested;
        playerFleetSyncRequested = false;
        return requested;
    }

    public static boolean fleetChanged(CampaignFleetAPI fleet) {
        if (fleet == null || fleet.getFleetData() == null) return false;

        boolean treeEnabled = SkillTreeSetting.enabled();
        boolean changed = fleet.isPlayerFleet() && syncRelinkedShips();
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            changed |= installTree(member);
            changed |= syncModuleTrees(member, member.getVariant());
            if (!treeEnabled && syncVariant(member, member.getVariant())) {
                member.setStatUpdateNeeded(true);
                changed = true;
            }
        }
        if (changed) {
            fleet.getFleetData().setSyncNeeded();
        }
        return changed;
    }

    private static boolean syncRelinkedShips() {
        boolean changed = false;
        for (String childId : TreeLinks.takeChildrenChangedSinceLastSync()) {
            FleetMemberAPI child = PlayerFleet.member(childId);
            if (child != null) {
                TreeLinks.measureOpRoom(child, child.getVariant());
                syncVariant(child, child.getVariant());
                child.setStatUpdateNeeded(true);
                changed = true;
            }
        }
        return changed;
    }

    public static boolean linkedTreeChanged(FleetMemberAPI parent) {
        boolean changed = false;
        for (FleetMemberAPI child : TreeLinks.activeChildren(parent)) {
            TreeLinks.measureOpRoom(child, child.getVariant());
            ShipEditSession.applyChange(child, null, PlayerFleet.cargoOrNull());
            changed = true;
        }
        return changed;
    }

    public static void treeSwitched() {
        requestPlayerFleetSync();
        PlayerFleetStats.markForStatUpdate();
    }

    public static void afterPlayerEngagement(CampaignFleetAPI playerFleet) {
        if (playerFleet == null) return;

        fleetChanged(playerFleet);
        raiseToLevelFloor(playerFleet);
    }

    public static Map<FleetMemberAPI, Integer> levelsChanged(CampaignFleetAPI fleet, Collection<FleetMemberAPI> levelledMembers) {
        if (levelledMembers.isEmpty()) return Map.of();

        Map<FleetMemberAPI, Integer> autoAllocatedCounts = new LinkedHashMap<>();
        for (FleetMemberAPI member : levelledMembers) {
            int autoAllocatedCount = TemplateLevelUp.spendFreeAllocations(member);
            syncModuleTrees(member, member.getVariant());
            if (autoAllocatedCount > 0) {
                autoAllocatedCounts.put(member, autoAllocatedCount);
            }
            member.setStatUpdateNeeded(true);
            linkedTreeChanged(member);
        }
        if (fleet != null && fleet.getFleetData() != null) {
            fleet.getFleetData().setSyncNeeded();
        }
        return autoAllocatedCounts;
    }

    public static boolean memberChanged(FleetMemberAPI member, ShipVariantAPI editedVariant) {
        boolean changed = installTree(member);
        ShipVariantAPI variantBeingEdited = editedVariant != null ? editedVariant : member.getVariant();
        changed |= raiseToLevelFloor(member, currentLevelFloor(), variantBeingEdited);
        changed |= syncResearchStation(member, variantBeingEdited);
        changed |= syncModuleTrees(member, member.getVariant());
        if (variantBeingEdited != member.getVariant()) {
            changed |= syncModuleTrees(member, variantBeingEdited);
        }
        if (variantBeingEdited != member.getVariant()) {
            changed |= installTree(variantBeingEdited);
        }
        changed |= syncVariant(member, variantBeingEdited);
        if (changed) {
            member.setStatUpdateNeeded(true);
        }
        linkedTreeChanged(member);
        return changed;
    }

    public static boolean syncVariant(FleetMemberAPI member, ShipVariantAPI variant) {
        ShipSkillData shipData = variant == null ? null : SkillDataResolver.resolve(member, variant);
        if (shipData == null) return false;

        List<AllocatedNode> placingNodes = SkillTreeEffectSource.placingNodes(shipData);
        return syncVariant(member, variant, placingNodes, SkillTreeEffectSource.phantomHullModIdsOf(placingNodes));
    }

    static boolean syncVariant(FleetMemberAPI member, ShipVariantAPI variant, List<AllocatedNode> allocatedNodes,
                               Set<String> phantomHullModIds) {
        if (SkillDataResolver.borrowsShipTree(member, variant) || ShipRecords.savedTreeOutOfReach(member, variant)) return false;
        if (!SkillTreeSetting.enabled() || !MasterSchematic.treeOpen(SkillDataResolver.resolve(member, variant))) {
            allocatedNodes = List.of();
            phantomHullModIds = Set.of();
        }
        boolean isNpcTree = SkillDataResolver.isNpcTree(variant);
        boolean reserveChanged = false;
        if (!isNpcTree) {
            SkillDataResolver.syncShipTag(member, variant);
            reserveChanged = OpReserveHullMods.sync(member, variant);
        }
        boolean ownPlayerTree = !isNpcTree && (member == null || !TreeLinks.runsLinkedTree(member.getId()));
        PhantomConflictWatch.inspect(member, variant, phantomHullModIds, ownPlayerTree);
        Set<String> placeableHullModIds = PhantomConflictWatch.withoutLearnedConflicts(phantomHullModIds, variant);
        PhantomConflictWatch.queueRevertsForBlocked(member, phantomHullModIds, placeableHullModIds, ownPlayerTree);
        PhantomConflictWatch.queueRevertsForFixedConflicts(member, variant, allocatedNodes, ownPlayerTree);
        boolean phantomsChanged = PhantomInstallSync.sync(placeableHullModIds, variant);
        boolean moduleCopiesRemoved = false;
        if (isNpcTree) {
            HullModConflictResolver.removeHullModsThatTriedToStripAPhantom(allocatedNodes, variant, false);
        } else {
            HullModConflictResolver.removeConflicts(allocatedNodes, variant);
            moduleCopiesRemoved = ModuleHullModCopies.remove(member, variant, SkillDataResolver.resolve(member, variant), allocatedNodes);
        }
        return phantomsChanged || reserveChanged || moduleCopiesRemoved;
    }

    private static boolean syncModuleTrees(FleetMemberAPI member, ShipVariantAPI variant) {
        if (!ModuleTrees.sync(member, variant)) return false;
        member.setStatUpdateNeeded(true);
        return true;
    }

    static boolean syncResearchStation(FleetMemberAPI member, ShipVariantAPI variant) {
        if (variant == null || !SkillTreeSetting.enabled() || SkillDataResolver.isNpcTree(variant)) return false;
        ShipSkillData shipData = ShipSkillDataManager.find(member.getId());
        return ResearchStationNodes.sync(shipData, ResearchStationAccess.of(variant, shipData).isFree());
    }

    static void raiseToLevelFloor(CampaignFleetAPI fleet) {
        int levelFloor = currentLevelFloor();
        boolean changed = false;
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            if (raiseToLevelFloor(member, levelFloor)) {
                changed = true;
                linkedTreeChanged(member);
            }
        }
        if (changed) {
            fleet.getFleetData().setSyncNeeded();
        }
    }

    public static int currentLevelFloor() {
        SectorAPI sector = Global.getSector();
        MutableCharacterStatsAPI playerStats = sector == null ? null : sector.getPlayerStats();
        if (playerStats == null || !SkillTreeSetting.enabled()) return 0;
        return ShipLevelSystem.levelFloor(playerStats.getLevel(), ShipLevelConfig.levelFloorPercent(), ShipLevelConfig.maxLevel());
    }

    static boolean raiseToLevelFloor(FleetMemberAPI member, int levelFloor) {
        return raiseToLevelFloor(member, levelFloor, member.getVariant());
    }

    private static boolean raiseToLevelFloor(FleetMemberAPI member, int levelFloor, ShipVariantAPI variant) {
        if (levelFloor <= 0) return false;
        ShipSkillData shipData = ShipSkillDataManager.get(member.getId());
        if (!ShipLevelSystem.raiseToLevel(shipData, levelFloor, SkillTree.getAllNodes().values())) return false;
        TemplateLevelUp.spendFreeAllocations(member, variant);
        member.setStatUpdateNeeded(true);
        return true;
    }

    private static boolean installTree(FleetMemberAPI member) {
        boolean changed = adoptNpcTree(member);
        if (SkillTreeSetting.enabled()) {
            changed |= DormantNodeWake.wake(member);
        }
        changed |= DoctrineRevertRelease.release(member);
        ShipVariantAPI variant = member.getVariant().hasHullMod(SkillTreeHullMod.ID) ? member.getVariant() : OwnedVariants.of(member);
        if (ensureAppliesLast(variant)) {
            changed = true;
        }
        if (changed) {
            member.setStatUpdateNeeded(true);
        }
        return changed;
    }

    private static boolean installTree(ShipVariantAPI variant) {
        boolean changed = false;
        if (NpcTreeTag.find(variant) != null) {
            clearNpcTree(variant);
            changed = true;
        }
        return ensureAppliesLast(variant) || changed;
    }

    public static boolean ensureAppliesLast(ShipVariantAPI variant) {
        if (!variant.hasHullMod(SkillTreeHullMod.ID)) {
            variant.addPermaMod(SkillTreeHullMod.ID);
        } else if (hasHullModsAfterOurs(variant)) {
            variant.removePermaMod(SkillTreeHullMod.ID);
            variant.addPermaMod(SkillTreeHullMod.ID);
        } else {
            return false;
        }
        return true;
    }

    private static boolean hasHullModsAfterOurs(ShipVariantAPI variant) {
        boolean seenOurs = false;
        for (String hullModId : variant.getHullMods()) {
            if (seenOurs && !isPlacedByTheTree(variant, hullModId)) {
                return true;
            }
            seenOurs |= SkillTreeHullMod.ID.equals(hullModId);
        }
        return false;
    }

    private static boolean isPlacedByTheTree(ShipVariantAPI variant, String hullModId) {
        return SkillConflictWarningHullMod.ID.equals(hullModId) || OpReserveHullMods.isReserveHullMod(hullModId)
                || InstalledHullMods.isInstalledBySkillTree(variant, hullModId);
    }

    private static boolean adoptNpcTree(FleetMemberAPI member) {
        String npcTreeTag = NpcTreeTag.find(member.getVariant());
        if (npcTreeTag == null) return false;

        NpcOfficers.forgetPersonality(member);
        ShipSkillData npcTree = NpcTreeTag.decode(npcTreeTag);
        if (npcTree != null && ShipSkillDataManager.get(member.getId()).isBlank() && NpcLevelCaps.keepsTreeOnRecovery(member.getVariant())) {
            npcTree.clearNpcBuild();
            npcTree.clearIntegrations();
            ShipTrees.dropFleetGrants(npcTree);
            dropNpcAnchors(npcTree);
            npcTree.capLevel(ShipLevelConfig.maxLevel());
            List<String> trimmedNodeIds = new ArrayList<>(FreeAllocations.trimToLevel(npcTree, SkillTree.getAllNodes(), SkillTree.topology()));
            trimmedNodeIds.addAll(ShipTrees.trimPaidNodes(npcTree, SkillTree.getAllNodes(), SkillTree.topology()));
            if (!trimmedNodeIds.isEmpty()) {
                Logger.getLogger(ShipTreeSync.class).info(ExiledSector.LOG_PREFIX + "Trimmed the nodes " + trimmedNodeIds + " from captured ship "
                        + member.getId() + ", leaving a tree as large as its level.");
            }
            ShipSkillDataManager.put(member.getId(), npcTree);
        }

        clearNpcTree(OwnedVariants.of(member));
        return true;
    }

    public static List<String> dropNpcAnchors(ShipSkillData adoptedTree) {
        NpcItems.unsocketAll(adoptedTree);
        return ShipTrees.releaseUnreachable(adoptedTree, SkillTree.topology(), StartingRoots.resolveId(adoptedTree),
                node -> !SkillTags.CORE_VOLUME.equals(node.getVolume())).nodeIds();
    }

    static void dropNpcTree(FleetMemberAPI member) {
        if (NpcTreeTag.find(member.getVariant()) == null) {
            return;
        }
        NpcOfficers.forgetPersonality(member);
        clearNpcTree(OwnedVariants.of(member));
        member.setStatUpdateNeeded(true);
    }

    private static void clearNpcTree(ShipVariantAPI variant) {
        NpcTreeTag.removeAll(variant);
        NpcLevelCaps.removeTag(variant);
        if (variant.hasHullMod(SkillTreeHullMod.ID) && !variant.getPermaMods().contains(SkillTreeHullMod.ID)) {
            variant.removeMod(SkillTreeHullMod.ID);
        }
        SkillTreeHullMod.restoreVariantRewrites(variant);
    }
}
