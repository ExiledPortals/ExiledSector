package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.record.NpcMemberMemory;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.tags.ShipProfile;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class NpcShipSlot {

    public static final String TAG_PREFIX = "exiledSector_npcPlanSlot:";
    static final String MEMORY_KEY = "$exiledSector_npcPlanSlots";
    static final String SEPARATOR = ":";

    private NpcShipSlot() {
    }

    public static void store(ShipVariantAPI variant, String planId, NpcSlotBuild slotBuild) {
        store(variant, planId, slotBuild.slotId(), slotBuild.buildId(), slotBuild.buildaroundId());
    }

    public static void remember(MemoryAPI fleetMemory, FleetMemberAPI member, String planId, NpcSlotBuild slotBuild) {
        NpcMemberMemory.of(fleetMemory, MEMORY_KEY)
                .put(member.getId(), idsText(planId, slotBuild.slotId(), slotBuild.buildId(), slotBuild.buildaroundId()));
    }

    static NpcSlotBuild remembered(MemoryAPI fleetMemory, FleetMemberAPI member) {
        return slotBuildOf(NpcMemberMemory.peek(fleetMemory, MEMORY_KEY, member.getId()), member.getHullSpec());
    }

    static String rememberedPlanId(MemoryAPI fleetMemory, FleetMemberAPI member) {
        return planIdIn(NpcMemberMemory.peek(fleetMemory, MEMORY_KEY, member.getId()));
    }

    public static void store(ShipVariantAPI variant, String planId, String slotId, String buildId) {
        store(variant, planId, slotId, buildId, null);
    }

    public static void store(ShipVariantAPI variant, String planId, String slotId, String buildId, String buildaroundId) {
        clear(variant);
        variant.addTag(TAG_PREFIX + idsText(planId, slotId, buildId, buildaroundId));
    }

    private static String idsText(String planId, String slotId, String buildId, String buildaroundId) {
        String buildPart = buildId == null && buildaroundId == null ? "" : SEPARATOR + (buildId == null ? "" : buildId);
        return planId + SEPARATOR + slotId + buildPart + (buildaroundId == null ? "" : SEPARATOR + buildaroundId);
    }

    public static void clear(ShipVariantAPI variant) {
        List<String> slotTags = new ArrayList<>();
        for (String tag : variant.getTags()) {
            if (tag.startsWith(TAG_PREFIX)) {
                slotTags.add(tag);
            }
        }
        slotTags.forEach(variant::removeTag);
    }

    public static NpcSlotBuild of(FleetMemberAPI member) {
        return member == null ? null : of(member.getVariant());
    }

    public static NpcSlotBuild of(ShipVariantAPI variant) {
        return variant == null ? null : slotBuildOf(storedIdsOf(variant), variant.getHullSpec());
    }

    private static NpcSlotBuild slotBuildOf(String storedIds, ShipHullSpecAPI hullSpec) {
        if (storedIds == null) {
            return null;
        }
        String[] ids = storedIds.split(SEPARATOR, -1);
        NpcBuildPlan plan = ids.length < 2 ? null : NpcBuildPlans.byId(ids[0]);
        NpcPlanSlot slot = plan == null ? null : plan.slot(ids[1]);
        if (slot == null) {
            return null;
        }
        NpcShipBuild storedBuild = ids.length > 2 ? slot.shipBuild(ids[2]) : null;
        if (storedBuild == null) {
            storedBuild = hullSpec == null ? slot.shipBuilds().get(0) : slot.shipBuildFor(NpcPlanHull.of(hullSpec));
        }
        NpcBuildaround storedBuildaround = ids.length > 3 ? slot.buildaround(ids[3]) : null;
        return storedBuildaround == null ? slot.with(storedBuild) : slot.with(storedBuild, storedBuildaround);
    }

    public static String planIdOf(ShipVariantAPI variant) {
        return planIdIn(storedIdsOf(variant));
    }

    private static String planIdIn(String storedIds) {
        int separator = storedIds == null ? -1 : storedIds.indexOf(SEPARATOR);
        return separator < 0 ? null : storedIds.substring(0, separator);
    }

    public static Set<NpcWeaponFamily> focusFamiliesOf(FleetMemberAPI member, ShipVariantAPI weaponsFrom) {
        return focusFamiliesOf(member, weaponsFrom, of(member));
    }

    public static Set<NpcWeaponFamily> focusFamiliesOf(FleetMemberAPI member, ShipVariantAPI weaponsFrom, NpcSlotBuild slotBuild) {
        NpcBuildIdentity weaponFocus = NpcBuildIdentity.focusOf(NpcWeaponShare.of(weaponsFrom), NpcHullFrame.of(member, ShipProfile.of(member)));
        return slotBuild == null ? weaponFocus.focusFamilies() : slotBuild.focusFamilies(weaponFocus);
    }

    private static String storedIdsOf(ShipVariantAPI variant) {
        if (variant == null || variant.getTags() == null) {
            return null;
        }
        for (String tag : variant.getTags()) {
            if (tag.startsWith(TAG_PREFIX)) {
                return tag.substring(TAG_PREFIX.length());
            }
        }
        return null;
    }
}
