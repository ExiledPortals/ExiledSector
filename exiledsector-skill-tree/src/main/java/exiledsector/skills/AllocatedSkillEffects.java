package exiledsector.skills;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.items.subroutine.doctrine.DoctrineOverrides;
import exiledsector.items.subroutine.EmptyShells;
import exiledsector.items.Item;
import exiledsector.items.hull.HullItem;
import exiledsector.items.hull.SocketedHullItemRequirements;
import exiledsector.items.ItemStore;
import exiledsector.items.NodeSocketable;
import exiledsector.items.subroutine.RadiusUniques;
import exiledsector.items.subroutine.RootConduits;
import exiledsector.items.subroutine.Subroutine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class AllocatedSkillEffects {

    public record NodeParts(List<SkillTypeEffect> own, List<SkillTypeEffect> subroutine, List<SkillTypeEffect> doctrine) {

        public NodeParts {
            own = Collections.unmodifiableList(own);
            subroutine = Collections.unmodifiableList(subroutine);
            doctrine = Collections.unmodifiableList(doctrine);
        }

        public List<SkillTypeEffect> all() {
            List<SkillTypeEffect> all = new ArrayList<>(own.size() + subroutine.size() + doctrine.size());
            all.addAll(own);
            all.addAll(subroutine);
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

    public static List<SkillTypeEffect> withoutHullItems(ShipSkillData data, HullSize hullSize) {
        return treeEffects(data, AllocatedNode.of(data), hullSize, false);
    }

    private static List<SkillTypeEffect> treeEffects(ShipSkillData data, List<AllocatedNode> allocatedNodes, HullSize hullSize,
                                                     boolean hullItemsIncluded) {
        List<SkillTypeEffect> effects = new ArrayList<>();
        RadiusUniques.Shaping shaping = RadiusUniques.of(data);
        for (AllocatedNode allocated : allocatedNodes) {
            if (!shaping.silences(allocated.node().getId())) {
                effects.addAll(nodeParts(data, allocated, hullSize, shaping, hullItemsIncluded).all());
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
                                       boolean hullItemsIncluded) {
        float factor = shaping.effectFactor(allocated.node().getId());
        List<SkillTypeEffect> doctrine = RadiusUniques.boosted(doctrineEffects(data, allocated, hullSize), factor);
        List<SkillTypeEffect> own = RadiusUniques.boosted(ownEffects(data, allocated, hullSize), factor);
        if (isVanillaPassthrough(allocated)) {
            return new NodeParts(own, List.of(), doctrine);
        }
        return new NodeParts(own, subroutineEffects(data, allocated, hullSize, hullItemsIncluded), doctrine);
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

    private static List<SkillTypeEffect> subroutineEffects(ShipSkillData data, AllocatedNode allocated, HullSize hullSize, boolean hullItemsIncluded) {
        List<SkillTypeEffect> applied = new ArrayList<>();
        String socketNodeId = allocated.node().getId();
        Item socketed = ItemStore.lookup(data.getSocketedItem(socketNodeId));
        SkillTypeEffect conduit = socketed instanceof Subroutine ? RootConduits.effectAt(data, socketNodeId) : null;
        if (conduit != null && conduit.magnitude() > 0f) {
            applied.add(conduit);
        }
        if (socketed != null && NodeSocketable.fits(socketed, allocated.node()) && socketedItemApplies(data, socketed, socketNodeId, hullItemsIncluded)) {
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

    private static boolean socketedItemApplies(ShipSkillData data, Item socketed, String socketNodeId, boolean hullItemsIncluded) {
        if (!(socketed instanceof HullItem)) {
            return true;
        }
        return hullItemsIncluded && SocketedHullItemRequirements.unmetRequirement(data, socketNodeId) == null;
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
