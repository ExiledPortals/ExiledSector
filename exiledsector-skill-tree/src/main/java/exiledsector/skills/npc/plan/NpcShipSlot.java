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

    public static void store(ShipVariantAPI variant, String planId, String slotId) {
        clear(variant);
        variant.addTag(TAG_PREFIX + planId + SEPARATOR + slotId);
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

    public static NpcPlanSlot of(FleetMemberAPI member) {
        return member == null ? null : of(member.getVariant());
    }

    public static NpcPlanSlot of(ShipVariantAPI variant) {
        String storedIds = storedIdsOf(variant);
        if (storedIds == null) {
            return null;
        }
        int separator = storedIds.indexOf(SEPARATOR);
        NpcBuildPlan plan = separator < 0 ? null : NpcBuildPlans.byId(storedIds.substring(0, separator));
        return plan == null ? null : plan.slot(storedIds.substring(separator + 1));
    }

    public static String planIdOf(ShipVariantAPI variant) {
        String storedIds = storedIdsOf(variant);
        int separator = storedIds == null ? -1 : storedIds.indexOf(SEPARATOR);
        return separator < 0 ? null : storedIds.substring(0, separator);
    }

    public static Set<NpcWeaponFamily> focusFamiliesOf(FleetMemberAPI member, ShipVariantAPI weaponsFrom) {
        NpcBuildIdentity weaponFocus = NpcBuildIdentity.focusOf(NpcWeaponShare.of(weaponsFrom), NpcHullFrame.of(member, ShipProfile.of(member)));
        NpcPlanSlot slot = of(member);
        return slot == null ? weaponFocus.focusFamilies() : slot.focusFamilies(weaponFocus);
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
