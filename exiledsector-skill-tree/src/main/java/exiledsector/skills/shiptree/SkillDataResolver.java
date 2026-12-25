package exiledsector.skills.shiptree;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.persistence.ShipRecords;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.npc.build.NpcTreeRoots;
import exiledsector.skills.npc.record.NpcTreeTag;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SkillDataResolver {

    private static final String OP_COST_REFRESH_MOD_ID = "exiledSector_opCostRefresh";
    private static final int MAX_CACHED_NPC_TREES = 1024;
    private static final Map<String, ShipSkillData> NPC_TREES = Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, ShipSkillData> eldest) {
            return size() > MAX_CACHED_NPC_TREES;
        }
    });

    private SkillDataResolver() {
    }

    public static ShipSkillData resolve(FleetMemberAPI member, ShipVariantAPI variant) {
        return ShipRecords.resolve(member, variant);
    }

    public static ShipSkillData npcRecord(ShipVariantAPI variant) {
        String npcTag = NpcTreeTag.find(variant);
        if (npcTag == null) {
            return null;
        }
        ShipSkillData cached = NPC_TREES.get(npcTag);
        if (cached != null) {
            return cached;
        }
        ShipSkillData decoded = decodeOrEmpty(npcTag);
        ShipSkillData decodedMeanwhile = NPC_TREES.putIfAbsent(npcTag, decoded);
        return decodedMeanwhile != null ? decodedMeanwhile : decoded;
    }

    public static boolean borrowsShipTree(FleetMemberAPI member, ShipVariantAPI variant) {
        return member != null && NpcTreeTag.find(variant) == null && ShipSkillDataManager.find(member.getId()) == null
                && ShipRecords.taggedTree(variant) != null && ShipRecords.isOutsideFleet(member);
    }

    public static boolean isNpcTree(ShipVariantAPI variant) {
        return NpcTreeTag.find(variant) != null;
    }

    public static void syncShipTag(FleetMemberAPI member, ShipVariantAPI variant) {
        if (member == null || variant == null) {
            return;
        }
        String wanted = ShipSkillDataManager.hasRecordOrModuleRecords(member.getId()) ? ShipRecords.SHIP_TAG_PREFIX + member.getId() : null;
        List<String> stale = null;
        for (String tag : variant.getTags()) {
            if (tag.startsWith(ShipRecords.SHIP_TAG_PREFIX) && !tag.equals(wanted)) {
                if (stale == null) {
                    stale = new ArrayList<>();
                }
                stale.add(tag);
            }
        }
        boolean changed = stale != null;
        if (stale != null) {
            stale.forEach(variant::removeTag);
        }
        if (wanted != null && !variant.hasTag(wanted)) {
            variant.addTag(wanted);
            changed = true;
        }
        if (changed) {
            forgetCachedOpCostStats(variant);
        }
    }

    public static void clearCache() {
        NPC_TREES.clear();
    }

    private static void forgetCachedOpCostStats(ShipVariantAPI variant) {
        if (!variant.hasHullMod(OP_COST_REFRESH_MOD_ID)) {
            variant.addMod(OP_COST_REFRESH_MOD_ID);
            variant.removeMod(OP_COST_REFRESH_MOD_ID);
        }
    }

    private static ShipSkillData decodeOrEmpty(String tag) {
        ShipSkillData data = NpcTreeTag.decode(tag);
        return data != null ? data : NpcTreeRoots.emptyTree();
    }
}
