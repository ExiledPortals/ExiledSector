package exiledsector.skills.allocation;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.items.doctrine.DoctrineOverrides;
import exiledsector.items.subroutine.EmptyShells;
import exiledsector.items.HullItem;
import exiledsector.items.Item;
import exiledsector.items.hull.SectionItem;
import exiledsector.items.SocketedHullItemRequirements;
import exiledsector.items.ItemStore;
import exiledsector.items.NodeSocketable;
import exiledsector.items.subroutine.RadiusUniques;
import exiledsector.items.subroutine.RootConduits;
import exiledsector.items.subroutine.Subroutine;
import exiledsector.skills.integration.IntegratedNodes;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillTypeEffect;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class AllocatedSkillEffects {

    public record NodeParts(List<SkillTypeEffect> own, List<SkillTypeEffect> socketed, List<SkillTypeEffect> doctrine) {

        public NodeParts {
            own = Collections.unmodifiableList(own);
            socketed = Collections.unmodifiableList(socketed);
            doctrine = Collections.unmodifiableList(doctrine);
        }

        public List<SkillTypeEffect> all() {
            List<SkillTypeEffect> all = new ArrayList<>(own.size() + socketed.size() + doctrine.size());
            all.addAll(own);
            all.addAll(socketed);
            all.addAll(doctrine);
            return all;
        }
    }

    private AllocatedSkillEffects() {
    }

    public static List<SkillEffect> forData(ShipSkillData data, HullSize hullSize) {
        return forNodes(data, AllocatedNode.of(data), hullSize);
    }

    public static List<SkillEffect> forNodes(ShipSkillData data, List<AllocatedNode> allocatedNodes, HullSize hullSize) {
        List<SkillEffect> effects = new ArrayList<>();
        for (SkillTypeEffect effect : treeEffects(data, allocatedNodes, hullSize)) {
            effects.add(effect.effect());
        }
        return effects;
    }

    public static List<SkillTypeEffect> treeEffects(ShipSkillData data, List<AllocatedNode> allocatedNodes, HullSize hullSize) {
        return treeEffects(data, allocatedNodes, hullSize, true);
    }

    public static List<SkillTypeEffect> withoutSectionItems(ShipSkillData data, HullSize hullSize) {
        return treeEffects(data, AllocatedNode.of(data), hullSize, false);
    }

    private static List<SkillTypeEffect> treeEffects(ShipSkillData data, List<AllocatedNode> allocatedNodes, HullSize hullSize,
                                                     boolean sectionItemsIncluded) {
        List<SkillTypeEffect> effects = new ArrayList<>();
        RadiusUniques.Shaping shaping = RadiusUniques.of(data);
        for (AllocatedNode allocated : allocatedNodes) {
            if (!shaping.silences(allocated.node().getId())) {
                effects.addAll(nodeParts(data, allocated, hullSize, shaping, sectionItemsIncluded).all());
            }
        }
        return effects;
    }

    public static List<SkillTypeEffect> treeEffects(ShipSkillData data, AllocatedNode allocated, HullSize hullSize) {
        RadiusUniques.Shaping shaping = RadiusUniques.of(data);
        return shaping.silences(allocated.node().getId()) ? List.of() : nodeParts(data, allocated, hullSize, shaping).all();
    }

    public static NodeParts nodeParts(ShipSkillData data, AllocatedNode allocated, HullSize hullSize, RadiusUniques.Shaping shaping) {
        return nodeParts(data, allocated, hullSize, shaping, true);
    }

    private static NodeParts nodeParts(ShipSkillData data, AllocatedNode allocated, HullSize hullSize, RadiusUniques.Shaping shaping,
                                       boolean sectionItemsIncluded) {
        float factor = shaping.effectFactor(allocated.node().getId());
        List<SkillTypeEffect> doctrine = RadiusUniques.boosted(doctrineEffects(data, allocated, hullSize), factor);
        List<SkillTypeEffect> own = RadiusUniques.boosted(ownEffects(data, allocated, hullSize), factor);
        if (isVanillaPassthrough(allocated)) {
            return new NodeParts(own, List.of(), doctrine);
        }
        return new NodeParts(own, socketedItemEffects(data, allocated, hullSize, sectionItemsIncluded), doctrine);
    }

    private static List<SkillTypeEffect> doctrineEffects(ShipSkillData data, AllocatedNode allocated, HullSize hullSize) {
        List<SkillTypeEffect> applied = new ArrayList<>();
        for (SkillTypeEffect effect : DoctrineOverrides.addedEffects(data, allocated.node(), hullSize)) {
            if (appliesTo(data, effect.effect())) {
                applied.add(effect);
            }
        }
        return applied;
    }

    public static boolean isVanillaPassthrough(AllocatedNode allocated) {
        return allocated.effectiveType().getVanillaHullModId() != null;
    }

    private static List<SkillTypeEffect> socketedItemEffects(ShipSkillData data, AllocatedNode allocated, HullSize hullSize, boolean sectionItemsIncluded) {
        List<SkillTypeEffect> applied = new ArrayList<>();
        String socketNodeId = allocated.node().getId();
        Item socketed = ItemStore.lookup(data.getSocketedItem(socketNodeId));
        SkillTypeEffect conduit = socketed instanceof Subroutine ? RootConduits.effectAt(data, socketNodeId) : null;
        if (conduit != null && conduit.magnitude() > 0f) {
            applied.add(conduit);
        }
        if (socketed != null && NodeSocketable.fits(socketed, allocated.node()) && socketedItemApplies(data, socketed, socketNodeId, sectionItemsIncluded)) {
            for (SkillTypeEffect effect : socketed.skillEffects(hullSize)) {
                SkillEffect emptyShellAffinity = EmptyShells.affinityOf(effect.effect());
                if (emptyShellAffinity != null) {
                    applied.add(new SkillTypeEffect(emptyShellAffinity, effect.magnitude() * EmptyShells.emptyShellCount(data, socketNodeId)));
                } else if (appliesTo(data, effect.effect())) {
                    applied.add(effect);
                }
            }
        }
        return applied;
    }

    private static boolean socketedItemApplies(ShipSkillData data, Item socketed, String socketNodeId, boolean sectionItemsIncluded) {
        if (socketed instanceof SectionItem && !sectionItemsIncluded) {
            return false;
        }
        return !(socketed instanceof HullItem hullItem) || !hullItem.hasRequirement()
                || SocketedHullItemRequirements.unmetRequirement(data, socketNodeId) == null;
    }

    private static List<SkillTypeEffect> ownEffects(ShipSkillData data, AllocatedNode allocated, HullSize hullSize) {
        List<SkillTypeEffect> applied = new ArrayList<>();
        for (SkillTypeEffect effect : IntegratedNodes.effectsFor(data, allocated.node().getId(), allocated.effectiveType(), hullSize)) {
            if (appliesTo(data, effect.effect())) {
                applied.add(effect);
            }
        }
        return applied;
    }

    static boolean appliesTo(ShipSkillData data, SkillEffect effect) {
        return !data.isNpcBuild() || effect.appliesToNpcShips();
    }
}
