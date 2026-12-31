package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import exiledsector.compat.SecretsOfTheFrontierCompat;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.ShipSystemCharges;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.allocation.NodeEligibility;
import exiledsector.skills.npc.identity.NpcConvertedHangar;
import exiledsector.skills.npc.identity.NpcCriticalPointArmor;
import exiledsector.skills.npc.identity.NpcSafetyOverrides;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.SkillTags;
import exiledsector.skills.tags.WeaponKind;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class NpcNodeFit {

    private NpcNodeFit() {
    }

    public static NpcBuildaroundShortfall treeShortfall(NpcRequiredNode node) {
        NpcBuildaroundShortfall firstShortfall = null;
        for (String typeId : node.typeIds()) {
            NpcBuildaroundShortfall shortfall = typeShortfall(typeId, node.integrated());
            if (shortfall == null) {
                return null;
            }
            firstShortfall = firstShortfall == null ? shortfall : firstShortfall;
        }
        return firstShortfall;
    }

    private static NpcBuildaroundShortfall typeShortfall(String typeId, boolean integrated) {
        SkillType type = SkillTree.getType(typeId);
        if (type == null) {
            return NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.MISSING_NODE, typeId);
        }
        if (NpcReachableNodes.lockedWormhole(type)) {
            return NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.LOCKED_NODE, typeId);
        }
        if (NpcReachableNodes.of(typeId).isEmpty()) {
            String gateTag = NpcReachableNodes.lockingGateTag(typeId);
            return gateTag == null ? NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.NOT_IN_TREE, typeId)
                    : NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.GATED_NODE, typeId, gateTag);
        }
        return integrated && !type.isIntegrable() ? NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.NOT_INTEGRABLE, typeId) : null;
    }

    static boolean hullTakes(NpcRequiredNode node, ShipHullSpecAPI hullSpec) {
        return hullShortfall(node, hullSpec) == null;
    }

    static NpcBuildaroundShortfall hullShortfall(NpcRequiredNode node, ShipHullSpecAPI hullSpec) {
        String typeId = node.typeId();
        SkillType type = SkillTree.getType(typeId);
        if (type != null && type.getTags().contains(SkillTags.AI_SUBSYSTEM)) {
            return notAllowed(typeId, NpcBuildaroundShortfall.AI_SUBSYSTEM);
        }
        NpcBuildaroundShortfall treeShortfall = treeShortfall(node);
        if (treeShortfall != null) {
            return treeShortfall;
        }
        String npcRefusal = npcRefusal(typeId, hullSpec);
        if (npcRefusal != null) {
            return notAllowed(typeId, npcRefusal);
        }
        NodeEligibility.Block block = NodeEligibility.check(NpcReachableNodes.of(typeId).get(0), null,
                hullContext(hullSpec).withCampaignTypes(Set.of(typeId)));
        return block == null ? null : notAllowed(typeId, blockDetail(block));
    }

    private static NpcBuildaroundShortfall notAllowed(String typeId, String detail) {
        return NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.NODE_NOT_ALLOWED, typeId, detail);
    }

    private static String blockDetail(NodeEligibility.Block block) {
        return block.detail() == null ? block.kind().name() : block.kind().name() + ": " + block.detail();
    }

    private static String npcRefusal(String typeId, ShipHullSpecAPI hullSpec) {
        if (NpcSafetyOverrides.TYPE_ID.equals(typeId)) {
            if (hullSpec.getHullSize() == HullSize.CAPITAL_SHIP) {
                return NpcBuildaroundShortfall.CAPITAL;
            }
            return hullSpec.getFighterBays() > 0 ? NpcBuildaroundShortfall.CARRIER : null;
        }
        if (NpcCriticalPointArmor.TYPE_ID.equals(typeId)) {
            return NpcCriticalPointArmor.beatsHeavyArmor(hullSpec) ? null : NpcBuildaroundShortfall.HEAVY_ARMOR_AS_GOOD;
        }
        return NpcConvertedHangar.TYPE_ID.equals(typeId) && !NpcConvertedHangar.possibleOnHull(hullSpec) ? NpcBuildaroundShortfall.NO_HANGAR_CONVERSION : null;
    }

    private static NodeEligibility.Context hullContext(ShipHullSpecAPI hullSpec) {
        Set<String> builtInMods = hullSpec.getBuiltInMods() == null ? Set.of() : new HashSet<>(hullSpec.getBuiltInMods());
        boolean automated = hullSpec.hasTag(Tags.AUTOMATED) || builtInMods.contains(HullMods.AUTOMATED);
        ShipProfile profile = new ShipProfile(hullSpec.getHullSize(), hullSpec.getShieldType(), hullSpec.getFighterBays(), mountableKinds(hullSpec), false,
                hullSpec.getArmorRating(), hullSpec.isPhase(), ShipSystemCharges.limited(hullSpec), ShipFacts.onlyBuiltInWings(hullSpec), false, automated,
                ShipProfile.scriptedHull(hullSpec), SecretsOfTheFrontierCompat.hasConcordShift(hullSpec), ShipProfile.hasLargeBallisticSlot(hullSpec));
        ShipFacts facts = ShipFacts.of(hullSpec, builtInMods::contains, builtInMods::contains);
        return new NodeEligibility.Context(List.of(), hullSpec.getShieldType(), facts, NpcReachableNodes::lockedWormhole, profile);
    }

    private static Set<WeaponKind> mountableKinds(ShipHullSpecAPI hullSpec) {
        Set<WeaponKind> kinds = EnumSet.noneOf(WeaponKind.class);
        for (WeaponSlotAPI slot : hullSpec.getAllWeaponSlotsCopy()) {
            if (!NpcHullFrame.isMount(slot)) {
                continue;
            }
            WeaponType slotType = slot.getWeaponType();
            if (mounts(slotType, WeaponType.BALLISTIC)) {
                kinds.add(WeaponKind.BALLISTIC);
            }
            if (mounts(slotType, WeaponType.MISSILE)) {
                kinds.add(WeaponKind.MISSILE);
            }
            if (mounts(slotType, WeaponType.ENERGY)) {
                kinds.addAll(EnumSet.of(WeaponKind.ENERGY, WeaponKind.NON_BEAM_ENERGY, WeaponKind.BEAM, WeaponKind.OFFENSIVE_BEAM));
            }
        }
        return kinds;
    }

    private static boolean mounts(WeaponType slotType, WeaponType weaponType) {
        return slotType == weaponType || slotType == WeaponType.UNIVERSAL
                || slotType == WeaponType.HYBRID && weaponType != WeaponType.MISSILE
                || slotType == WeaponType.COMPOSITE && weaponType != WeaponType.ENERGY
                || slotType == WeaponType.SYNERGY && weaponType != WeaponType.BALLISTIC;
    }
}
