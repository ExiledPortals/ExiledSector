package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.tags.ShipProfile;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class NpcShipSlot {

    public static final String TAG_PREFIX = "exiledSector_npcPlanSlot:";
    static final String SEPARATOR = ":";

    private NpcShipSlot() {
    }

    public static void store(ShipVariantAPI variant, String planId, NpcSlotBuild slotBuild) {
        store(variant, planId, slotBuild.slotId(), slotBuild.buildId());
    }

    public static void store(ShipVariantAPI variant, String planId, String slotId, String buildId) {
        clear(variant);
        variant.addTag(TAG_PREFIX + planId + SEPARATOR + slotId + (buildId == null ? "" : SEPARATOR + buildId));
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
        String storedIds = storedIdsOf(variant);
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
        if (storedBuild != null) {
            return slot.with(storedBuild);
        }
        return variant.getHullSpec() == null ? slot.with(slot.shipBuilds().get(0)) : slot.with(slot.shipBuildFor(NpcPlanHull.of(variant.getHullSpec())));
    }

    public static String planIdOf(ShipVariantAPI variant) {
        String storedIds = storedIdsOf(variant);
        int separator = storedIds == null ? -1 : storedIds.indexOf(SEPARATOR);
        return separator < 0 ? null : storedIds.substring(0, separator);
    }

    public static Set<NpcWeaponFamily> focusFamiliesOf(FleetMemberAPI member, ShipVariantAPI weaponsFrom) {
        NpcBuildIdentity weaponFocus = NpcBuildIdentity.focusOf(NpcWeaponShare.of(weaponsFrom), NpcHullFrame.of(member, ShipProfile.of(member)));
        NpcSlotBuild slotBuild = of(member);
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
