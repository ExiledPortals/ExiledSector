package exiledsector.effectsource.module;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.FleetMemberType;
import com.fs.starfarer.api.loading.VariantSource;
import exiledsector.ModSettings;
import exiledsector.OwnedVariants;
import exiledsector.PlayerFleet;
import exiledsector.VariantTags;
import exiledsector.effectsource.phantom.PhantomInstallSync;
import exiledsector.persistence.ShipRecords;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.FreeAllocations;
import exiledsector.skills.shiptree.SkillDataResolver;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.skills.progression.ShipLevelSystem;
import exiledsector.combat.Flagships;

import exiledsector.skills.template.TemplateLevelUp;
import exiledsector.effectsource.ModuleLinks;
import exiledsector.effectsource.OpReserveHullMods;
import exiledsector.effectsource.ShipTreeSync;
import exiledsector.effectsource.SkillTreeHullMod;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ModuleTrees {

    public static final String FIELD_ID = "exiledSector_moduleTreesAdvanced";
    public static final boolean DEFAULT_ADVANCED = false;
    private static final Map<String, FleetMemberAPI> STAND_INS = new HashMap<>();
    private static final Map<String, FleetMemberAPI> DOCKED_STAND_INS = new HashMap<>();

    private ModuleTrees() {
    }

    public static boolean advanced() {
        return ModSettings.booleanOr(FIELD_ID, DEFAULT_ADVANCED);
    }

    public static boolean active() {
        return advanced() && SkillTreeSetting.enabled();
    }

    public static String recordId(String parentMemberId, String slotId) {
        return ShipRecords.moduleRecordId(parentMemberId, slotId);
    }

    public static boolean isModuleRecordId(String recordId) {
        return ShipRecords.isModuleRecordId(recordId);
    }

    public static String parentIdOf(String recordId) {
        return ShipRecords.moduleParentId(recordId);
    }

    public static String slotIdOf(String recordId) {
        return ShipRecords.moduleSlotId(recordId);
    }

    public static boolean isModule(FleetMemberAPI member) {
        return member != null && isModuleRecordId(member.getId());
    }

    public static String slotOf(FleetMemberAPI moduleMember) {
        return isModule(moduleMember) ? slotIdOf(moduleMember.getId()) : null;
    }

    public static boolean hasModuleTrees(FleetMemberAPI parentMember, ShipVariantAPI parentVariant) {
        return active() && !moduleSlots(parentMember, parentVariant).isEmpty();
    }

    public static boolean hasOwnTrees(ShipVariantAPI parentVariant) {
        if (parentVariant == null || !ModuleLinks.hasModules(parentVariant)) {
            return false;
        }
        for (String slotId : parentVariant.getModuleSlots()) {
            if (isModuleRecordId(ShipRecords.taggedShipId(parentVariant.getModuleVariant(slotId)))) {
                return true;
            }
        }
        return false;
    }

    public static List<String> moduleSlots(FleetMemberAPI parentMember, ShipVariantAPI parentVariant) {
        List<String> slotIds = new ArrayList<>();
        if (!canHoldModuleTrees(parentMember, parentVariant)) {
            return slotIds;
        }
        for (String slotId : parentVariant.getModuleSlots()) {
            ShipVariantAPI moduleVariant = parentVariant.getModuleVariant(slotId);
            if (moduleVariant != null && dockedShipId(moduleVariant) == null) {
                slotIds.add(slotId);
            }
        }
        return slotIds;
    }

    public static FleetMemberAPI moduleMember(FleetMemberAPI parentMember, ShipVariantAPI parentVariant, String slotId) {
        if (!active() || !moduleSlots(parentMember, parentVariant).contains(slotId)) {
            return null;
        }
        syncModule(parentMember, parentVariant, slotId);
        return STAND_INS.get(recordId(parentMember.getId(), slotId));
    }

    public static Map<String, String> dockedShips(FleetMemberAPI parentMember, ShipVariantAPI parentVariant) {
        Map<String, String> shipIdsBySlot = new LinkedHashMap<>();
        if (parentMember == null || isModule(parentMember) || !ModuleLinks.hasModules(parentVariant)) {
            return shipIdsBySlot;
        }
        for (String slotId : parentVariant.getModuleSlots()) {
            String dockedShipId = dockedShipId(parentVariant.getModuleVariant(slotId));
            if (dockedShipId != null) {
                shipIdsBySlot.put(slotId, dockedShipId);
            }
        }
        return shipIdsBySlot;
    }

    public static String slotHolding(String parentMemberId, ShipVariantAPI parentVariant, ShipVariantAPI moduleVariant) {
        if (moduleVariant == null || !ModuleLinks.hasModules(parentVariant)) {
            return null;
        }
        List<String> slotIds = parentVariant.getModuleSlots();
        for (String slotId : slotIds) {
            if (parentVariant.getModuleVariant(slotId) == moduleVariant) {
                return slotId;
            }
        }
        String taggedId = ShipRecords.taggedShipId(moduleVariant);
        if (isModuleRecordId(taggedId) && parentIdOf(taggedId).equals(parentMemberId) && slotIds.contains(slotIdOf(taggedId))) {
            return slotIdOf(taggedId);
        }
        return onlySlotWithHull(parentVariant, moduleVariant.getHullSpec() == null ? null : moduleVariant.getHullSpec().getHullId());
    }

    private static String onlySlotWithHull(ShipVariantAPI parentVariant, String hullId) {
        String match = null;
        for (String slotId : parentVariant.getModuleSlots()) {
            ShipVariantAPI slotVariant = parentVariant.getModuleVariant(slotId);
            if (hullId != null && slotVariant != null && slotVariant.getHullSpec() != null && hullId.equals(slotVariant.getHullSpec().getHullId())) {
                if (match != null) {
                    return null;
                }
                match = slotId;
            }
        }
        return match;
    }

    public static FleetMemberAPI dockedParentOf(String dockedShipId) {
        if (dockedShipId == null) {
            return null;
        }
        for (FleetMemberAPI member : PlayerFleet.members()) {
            if (dockedShips(member, member.getVariant()).containsValue(dockedShipId)) {
                return member;
            }
        }
        return null;
    }

    public static FleetMemberAPI dockedMember(FleetMemberAPI parentMember, ShipVariantAPI parentVariant, String slotId) {
        String dockedShipId = dockedShips(parentMember, parentVariant).get(slotId);
        if (dockedShipId == null) {
            return null;
        }
        ShipVariantAPI dockedVariant = parentVariant.getModuleVariant(slotId);
        FleetMemberAPI standIn = DOCKED_STAND_INS.get(dockedShipId);
        if (standIn == null) {
            standIn = Global.getFactory().createFleetMember(FleetMemberType.SHIP, dockedVariant);
            standIn.setId(dockedShipId);
            DOCKED_STAND_INS.put(dockedShipId, standIn);
        }
        if (standIn.getVariant() != dockedVariant) {
            standIn.setVariant(dockedVariant, false, false);
        }
        standIn.setFleetCommanderForStats(Flagships.fleetCommanderOf(parentMember), parentMember.getFleetData());
        return standIn;
    }

    public static FleetMemberAPI treeMember(String recordId, FleetMemberAPI placeMember) {
        if (placeMember == null || placeMember.getId().equals(recordId)) {
            return placeMember;
        }
        ShipVariantAPI placeVariant = placeMember.getVariant();
        if (isModuleRecordId(recordId)) {
            return parentIdOf(recordId).equals(placeMember.getId()) ? moduleMember(placeMember, placeVariant, slotIdOf(recordId)) : null;
        }
        for (Map.Entry<String, String> dockedShip : dockedShips(placeMember, placeVariant).entrySet()) {
            if (dockedShip.getValue().equals(recordId)) {
                return dockedMember(placeMember, placeVariant, dockedShip.getKey());
            }
        }
        return null;
    }

    public static FleetMemberAPI memberForRecord(String moduleRecordId) {
        FleetMemberAPI cached = STAND_INS.get(moduleRecordId);
        if (cached != null) {
            return cached;
        }
        FleetMemberAPI parentMember = PlayerFleet.member(parentIdOf(moduleRecordId));
        return parentMember == null ? null : moduleMember(parentMember, parentMember.getVariant(), slotIdOf(moduleRecordId));
    }

    public static boolean sync(FleetMemberAPI parentMember, ShipVariantAPI parentVariant) {
        if (!canHoldModuleTrees(parentMember, parentVariant)) {
            return false;
        }
        boolean changed = false;
        if (!active()) {
            for (String slotId : parentVariant.getModuleSlots()) {
                changed |= clear(parentVariant.getModuleVariant(slotId));
            }
            return changed;
        }
        for (String slotId : moduleSlots(parentMember, parentVariant)) {
            changed |= syncModule(parentMember, parentVariant, slotId);
        }
        return changed;
    }

    public static void clearCache() {
        STAND_INS.clear();
        DOCKED_STAND_INS.clear();
    }

    static boolean mirrorProgress(ShipSkillData parentData, ShipSkillData moduleData, int levelFloor) {
        int parentLevel = Math.max(parentData == null ? 0 : parentData.getLevel(), levelFloor);
        boolean levelChanged = false;
        if (moduleData.getLevel() < parentLevel) {
            levelChanged = ShipLevelSystem.raiseToLevel(moduleData, parentLevel, SkillTree.getAllNodes().values());
        } else if (moduleData.getLevel() > parentLevel) {
            moduleData.capLevel(parentLevel);
            FreeAllocations.trimToLevel(moduleData, SkillTree.getAllNodes(), SkillTree.topology());
            levelChanged = true;
        }
        float parentXp = parentData == null ? 0f : parentData.getXp();
        if (moduleData.getXp() != parentXp) {
            moduleData.addXp(parentXp - moduleData.getXp());
        }
        boolean unlocked = parentData != null && parentData.isMasterSchematicd() && moduleData.unlockSkillTree();
        return levelChanged || unlocked;
    }

    private static boolean canHoldModuleTrees(FleetMemberAPI parentMember, ShipVariantAPI parentVariant) {
        return parentMember != null && parentVariant != null && !isModule(parentMember) && ModuleLinks.hasModules(parentVariant)
                && parentVariant.getSource() != VariantSource.STOCK && !SkillDataResolver.isNpcTree(parentVariant);
    }

    private static String dockedShipId(ShipVariantAPI moduleVariant) {
        String taggedId = ShipRecords.taggedShipId(moduleVariant);
        return taggedId != null && !isModuleRecordId(taggedId) && ShipSkillDataManager.find(taggedId) != null ? taggedId : null;
    }

    private static boolean syncModule(FleetMemberAPI parentMember, ShipVariantAPI parentVariant, String slotId) {
        ShipVariantAPI moduleVariant = OwnedVariants.ofModule(parentVariant, slotId, parentVariant.getModuleVariant(slotId));
        String moduleRecordId = recordId(parentMember.getId(), slotId);
        ShipSkillData moduleData = ShipSkillDataManager.get(moduleRecordId);
        FleetMemberAPI standIn = standIn(parentMember, moduleVariant, moduleRecordId);
        boolean levelChanged = mirrorProgress(ShipSkillDataManager.find(parentMember.getId()), moduleData, ShipTreeSync.currentLevelFloor());
        if (levelChanged) {
            TemplateLevelUp.spendFreeAllocations(standIn, moduleVariant);
        }
        boolean changed = ShipTreeSync.ensureAppliesLast(moduleVariant);
        changed |= ShipTreeSync.syncVariant(standIn, moduleVariant);
        return changed || levelChanged;
    }

    private static FleetMemberAPI standIn(FleetMemberAPI parentMember, ShipVariantAPI moduleVariant, String moduleRecordId) {
        FleetMemberAPI standIn = STAND_INS.get(moduleRecordId);
        if (standIn == null) {
            standIn = Global.getFactory().createFleetMember(FleetMemberType.SHIP, moduleVariant);
            standIn.setId(moduleRecordId);
            STAND_INS.put(moduleRecordId, standIn);
        }
        if (standIn.getVariant() != moduleVariant) {
            standIn.setVariant(moduleVariant, false, false);
        }
        standIn.setShipName(parentMember.getShipName());
        standIn.setFleetCommanderForStats(Flagships.fleetCommanderOf(parentMember), parentMember.getFleetData());
        return standIn;
    }

    private static boolean clear(ShipVariantAPI moduleVariant) {
        if (moduleVariant == null || !isModuleRecordId(ShipRecords.taggedShipId(moduleVariant))) {
            return false;
        }
        OpReserveHullMods.removeAll(moduleVariant);
        PhantomInstallSync.sync(Set.of(), moduleVariant);
        SkillTreeHullMod.restoreVariantRewrites(moduleVariant);
        VariantTags.removeStartingWith(moduleVariant, ShipRecords.SHIP_TAG_PREFIX);
        if (moduleVariant.getPermaMods().contains(SkillTreeHullMod.ID)) {
            moduleVariant.removePermaMod(SkillTreeHullMod.ID);
        }
        return true;
    }
}
