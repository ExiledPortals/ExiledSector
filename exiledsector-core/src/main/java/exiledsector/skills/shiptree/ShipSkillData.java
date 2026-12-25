package exiledsector.skills.shiptree;

import exiledsector.skills.LinkCache;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ShipSkillData {

    public static final Map<String, String> SAVED_FIELD_NAMES = Map.of("unlockedSections", "unlockedSocketTypes",
            "hullItemsBySection", "frameworkItemsBySocketType", "paidItemCostIds", "chargedItemIds", "paidItemCostQuantities", "chargedItemQuantities",
            "pairGrantedNodeIds", "pairedFreeNodeIds", "subroutineGrantedNodeIds", "grantFreeNodeIds",
            "choiceSelections", "optionalSelections");

    final Set<String> allocatedNodeIds = new LinkedHashSet<>();
    Map<String, String> choiceSelections = new LinkedHashMap<>();
    int level = 0;
    float xp = 0f;
    int bankedFreeAllocations = 0;
    Set<String> freeNodeIds = new LinkedHashSet<>();
    Set<String> pairGrantedNodeIds = new LinkedHashSet<>();
    Set<String> subroutineGrantedNodeIds;
    transient Set<String> fleetGrantNodeIds;
    Set<String> replacementAllocatedNodeIds;
    String startingRootId;
    boolean npcBuild;
    Set<String> integratedNodeIds;
    Map<String, Integer> integrationStoryPoints;
    transient int revision;
    Map<String, String> socketedItems;
    Map<String, String> ghostedItems;
    Map<String, String> paidItemCostIds;
    Map<String, Float> paidItemCostQuantities;
    Set<String> dormantNodeIds;
    int frameworkPoints;
    boolean skillTreeUnlocked;
    List<String> unlockedSections;
    Map<String, String> hullItemsBySection;
    boolean autoAllocateTemplate;
    int extraLogisticsSlots;
    transient int pendingTemplateFreeAllocations;
    transient LinkCache<AnchorLinkMaps> anchorLinks;
    transient LinkCache<Map<String, List<String>>> grantLinks;
    transient ShipSkillData previewOf;

    record AnchorLinkMaps(Map<String, String> exitBySocketId, Map<String, String> socketByExitId) {
    }

    LinkCache<AnchorLinkMaps> anchorLinkCache() {
        if (anchorLinks == null) anchorLinks = new LinkCache<>();
        return anchorLinks;
    }

    LinkCache<Map<String, List<String>>> grantLinkCache() {
        if (grantLinks == null) grantLinks = new LinkCache<>();
        return grantLinks;
    }

    Set<String> freeNodeIds() {
        if (freeNodeIds == null) freeNodeIds = new LinkedHashSet<>();
        return freeNodeIds;
    }

    Set<String> dormantNodeIds() {
        if (dormantNodeIds == null) dormantNodeIds = new LinkedHashSet<>();
        return dormantNodeIds;
    }

    Set<String> pairGrantedNodeIds() {
        if (pairGrantedNodeIds == null) pairGrantedNodeIds = new LinkedHashSet<>();
        return pairGrantedNodeIds;
    }

    Set<String> replacementAllocatedNodeIds() {
        if (replacementAllocatedNodeIds == null) replacementAllocatedNodeIds = new LinkedHashSet<>();
        return replacementAllocatedNodeIds;
    }

    Set<String> subroutineGrantedNodeIds() {
        if (subroutineGrantedNodeIds == null) subroutineGrantedNodeIds = new LinkedHashSet<>();
        return subroutineGrantedNodeIds;
    }

    Set<String> fleetGrantNodeIds() {
        if (fleetGrantNodeIds == null) fleetGrantNodeIds = new LinkedHashSet<>();
        return fleetGrantNodeIds;
    }

    public String getSocketedItem(String nodeId) {
        return socketedItems == null ? null : socketedItems.get(nodeId);
    }

    public Map<String, String> getSocketedItems() {
        return socketedItems == null ? Map.of() : Collections.unmodifiableMap(socketedItems);
    }

    public boolean socketItem(String nodeId, String itemId) {
        revision++;
        if (!isAllocated(nodeId)) {
            return false;
        }
        if (socketedItems == null) socketedItems = new LinkedHashMap<>();
        socketedItems.put(nodeId, itemId);
        forgetGhostsOf(itemId);
        return true;
    }

    public String unsocketItem(String nodeId) {
        revision++;
        return socketedItems == null ? null : socketedItems.remove(nodeId);
    }

    public String getGhostedItem(String nodeId) {
        return ghostedItems == null ? null : ghostedItems.get(nodeId);
    }

    void ghostItem(String nodeId, String itemId) {
        revision++;
        if (ghostedItems == null) ghostedItems = new LinkedHashMap<>();
        ghostedItems.put(nodeId, itemId);
    }

    public String clearGhostedItem(String nodeId) {
        String itemId = ghostedItems == null ? null : ghostedItems.remove(nodeId);
        if (itemId != null) {
            revision++;
        }
        return itemId;
    }

    public void forgetGhostsOf(String itemId) {
        if (ghostedItems != null && ghostedItems.values().removeIf(itemId::equals)) {
            revision++;
        }
    }

    public int getExtraLogisticsSlots() {
        return extraLogisticsSlots;
    }

    public void addLogisticsSlot() {
        revision++;
        extraLogisticsSlots++;
    }

    public boolean isMasterSchematicd() {
        return skillTreeUnlocked;
    }

    public boolean unlockSkillTree() {
        if (skillTreeUnlocked) {
            return false;
        }
        revision++;
        skillTreeUnlocked = true;
        return true;
    }

    public boolean holdsRetiredHullUpgrades() {
        return unlockedSections != null || hullItemsBySection != null || frameworkPoints != 0;
    }

    public List<String> clearRetiredHullUpgrades() {
        revision++;
        List<String> sectionItemIds = hullItemsBySection == null ? List.of() : List.copyOf(hullItemsBySection.values());
        unlockedSections = null;
        hullItemsBySection = null;
        frameworkPoints = 0;
        return sectionItemIds;
    }

    public boolean holdsItem(String itemId) {
        return getSocketedItems().containsValue(itemId);
    }

    public void markChanged() {
        revision++;
    }

    public boolean isAllocated(String nodeId) {
        return allocatedNodeIds.contains(nodeId);
    }

    public String getChoiceSelection(String nodeId) {
        if (choiceSelections == null) return null;
        return choiceSelections.get(nodeId);
    }

    public boolean isSatisfied(String nodeId, String satisfiedRootId) {
        return isAllocated(nodeId) || nodeId.equals(satisfiedRootId);
    }

    public int revision() {
        return revision;
    }

    public boolean isFleetGranted(String nodeId) {
        return fleetGrantNodeIds != null && fleetGrantNodeIds.contains(nodeId);
    }

    public Set<String> getFleetGrantNodeIds() {
        return fleetGrantNodeIds == null ? Set.of() : Collections.unmodifiableSet(fleetGrantNodeIds);
    }

    public boolean isGrantFree(String nodeId) {
        return subroutineGrantedNodeIds != null && subroutineGrantedNodeIds.contains(nodeId);
    }

    public Set<String> getAllocatedNodeIds() {
        return allocatedNodeIds;
    }

    public int getLevel() {
        return level;
    }

    public float getXp() {
        return xp;
    }

    public int getBankedFreeAllocations() {
        return bankedFreeAllocations;
    }

    public boolean isFreeNode(String nodeId) {
        return freeNodeIds().contains(nodeId) || pairGrantedNodeIds().contains(nodeId) || isGrantFree(nodeId);
    }

    public boolean isAutoAllocatingTemplate() {
        return autoAllocateTemplate;
    }

    public void setAutoAllocateTemplate(boolean autoAllocate) {
        autoAllocateTemplate = autoAllocate;
    }

    public void bankLevelUpForTemplate() {
        bankedFreeAllocations++;
        pendingTemplateFreeAllocations++;
    }

    public int takePendingTemplateFreeAllocations() {
        int pending = pendingTemplateFreeAllocations;
        pendingTemplateFreeAllocations = 0;
        return pending;
    }

    public ShipSkillData previewCopy() {
        ShipSkillData copy = fullCopy();
        copy.previewOf = original();
        return copy;
    }

    public ShipSkillData fullCopy() {
        ShipSkillData copy = new ShipSkillData();
        copy.allocatedNodeIds.addAll(allocatedNodeIds);
        copy.choiceSelections = choiceSelections == null ? null : new LinkedHashMap<>(choiceSelections);
        copy.level = level;
        copy.xp = xp;
        copy.bankedFreeAllocations = bankedFreeAllocations;
        copy.freeNodeIds = copyOf(freeNodeIds);
        copy.pairGrantedNodeIds = copyOf(pairGrantedNodeIds);
        copy.subroutineGrantedNodeIds = copyOf(subroutineGrantedNodeIds);
        copy.fleetGrantNodeIds = copyOf(fleetGrantNodeIds);
        copy.replacementAllocatedNodeIds = copyOf(replacementAllocatedNodeIds);
        copy.startingRootId = startingRootId;
        copy.npcBuild = npcBuild;
        copy.integratedNodeIds = copyOf(integratedNodeIds);
        copy.integrationStoryPoints = integrationStoryPoints == null ? null : new LinkedHashMap<>(integrationStoryPoints);
        copy.socketedItems = socketedItems == null ? null : new LinkedHashMap<>(socketedItems);
        copy.ghostedItems = ghostedItems == null ? null : new LinkedHashMap<>(ghostedItems);
        copy.paidItemCostIds = paidItemCostIds == null ? null : new LinkedHashMap<>(paidItemCostIds);
        copy.paidItemCostQuantities = paidItemCostQuantities == null ? null : new LinkedHashMap<>(paidItemCostQuantities);
        copy.dormantNodeIds = copyOf(dormantNodeIds);
        copy.skillTreeUnlocked = skillTreeUnlocked;
        copy.autoAllocateTemplate = autoAllocateTemplate;
        copy.extraLogisticsSlots = extraLogisticsSlots;
        return copy;
    }

    public ShipSkillData original() {
        return previewOf != null ? previewOf : this;
    }

    private static Set<String> copyOf(Set<String> nodeIds) {
        return nodeIds == null ? null : new LinkedHashSet<>(nodeIds);
    }

    public void mirrorSocketedItems(ShipSkillData source) {
        revision++;
        socketedItems = source.socketedItems == null ? null : new LinkedHashMap<>(source.socketedItems);
    }

    public boolean isNpcBuild() {
        return npcBuild;
    }

    public void markNpcBuild() {
        revision++;
        npcBuild = true;
    }

    public void clearNpcBuild() {
        revision++;
        npcBuild = false;
    }

    public boolean isIntegrated(String nodeId) {
        return integratedNodeIds != null && integratedNodeIds.contains(nodeId);
    }

    public Set<String> getIntegratedNodeIds() {
        return integratedNodeIds == null ? Set.of() : Collections.unmodifiableSet(integratedNodeIds);
    }

    public boolean integrate(String nodeId) {
        if (integratedNodeIds == null) integratedNodeIds = new LinkedHashSet<>();
        if (!integratedNodeIds.add(nodeId)) {
            return false;
        }
        revision++;
        return true;
    }

    public boolean integrate(String nodeId, int storyPointsSpent) {
        if (!integrate(nodeId)) {
            return false;
        }
        if (integrationStoryPoints == null) integrationStoryPoints = new LinkedHashMap<>();
        integrationStoryPoints.put(nodeId, storyPointsSpent);
        return true;
    }

    public Integer storyPointsSpentIntegrating(String nodeId) {
        return integrationStoryPoints == null ? null : integrationStoryPoints.get(nodeId);
    }

    public boolean forgetIntegration(String nodeId) {
        if (integrationStoryPoints != null) {
            integrationStoryPoints.remove(nodeId);
        }
        if (integratedNodeIds == null || !integratedNodeIds.remove(nodeId)) {
            return false;
        }
        revision++;
        return true;
    }

    public void clearIntegrations() {
        if (integratedNodeIds != null && !integratedNodeIds.isEmpty()) {
            revision++;
        }
        integratedNodeIds = null;
        integrationStoryPoints = null;
    }

    public boolean isBlank() {
        return allocatedNodeIds.isEmpty() && getDormantNodeIds().isEmpty() && level == 0 && xp == 0f && bankedFreeAllocations == 0
                && !skillTreeUnlocked && extraLogisticsSlots == 0 && !holdsRetiredHullUpgrades() && (integratedNodeIds == null || integratedNodeIds.isEmpty())
                && !autoAllocateTemplate;
    }

    public Set<String> getDormantNodeIds() {
        return dormantNodeIds == null ? Set.of() : Collections.unmodifiableSet(dormantNodeIds);
    }

    public void addXp(float amount) {
        xp += amount;
    }

    public void subtractXp(float amount) {
        xp -= amount;
    }

    public void incrementLevel() {
        level++;
    }

    public void capLevel(int maxLevel) {
        if (level > maxLevel) {
            level = Math.max(0, maxLevel);
            revision++;
        }
    }

    public void addFreeAllocation() {
        bankedFreeAllocations++;
    }

    public Set<String> getReplacementAllocatedNodeIds() {
        return replacementAllocatedNodeIds == null ? Set.of() : Collections.unmodifiableSet(replacementAllocatedNodeIds);
    }

    public void keepAsOriginal(String nodeId) {
        if (replacementAllocatedNodeIds != null) {
            replacementAllocatedNodeIds.remove(nodeId);
        }
    }

    void charge(String nodeId, int opCost) {
        if (opCost > 0 && bankedFreeAllocations > 0) {
            bankedFreeAllocations--;
            freeNodeIds().add(nodeId);
        }
    }

    void release(String nodeId) {
        unsocketItem(nodeId);
        if (choiceSelections != null) {
            choiceSelections.remove(nodeId);
        }
        if (freeNodeIds().remove(nodeId)) {
            bankedFreeAllocations++;
        } else {
            pairGrantedNodeIds().remove(nodeId);
        }
        if (subroutineGrantedNodeIds != null) {
            subroutineGrantedNodeIds.remove(nodeId);
        }
        if (fleetGrantNodeIds != null) {
            fleetGrantNodeIds.remove(nodeId);
        }
        if (replacementAllocatedNodeIds != null) {
            replacementAllocatedNodeIds.remove(nodeId);
        }
    }
}
