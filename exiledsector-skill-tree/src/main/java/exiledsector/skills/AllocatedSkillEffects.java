package exiledsector.skills;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import exiledsector.items.subroutine.doctrine.DoctrineOverrides;
import exiledsector.items.subroutine.EmptyShells;
import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.items.NodeSocketable;
import exiledsector.items.subroutine.RadiusUniques;
import exiledsector.items.subroutine.RootConduits;
import exiledsector.items.subroutine.Subroutine;
import exiledsector.persistence.ShipSkillDataManager;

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

    public static List<SkillEffect> forMember(FleetMemberAPI member) {
        return forData(ShipSkillDataManager.get(member.getId()), member.getHullSpec().getHullSize());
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
        List<SkillTypeEffect> effects = new ArrayList<>();
        RadiusUniques.Shaping shaping = RadiusUniques.of(data);
        for (AllocatedNode allocated : allocatedNodes) {
            if (!shaping.silences(allocated.node().getId())) {
                effects.addAll(nodeParts(data, allocated, hullSize, shaping).all());
            }
        }
        return effects;
    }

    public static List<SkillTypeEffect> treeEffects(ShipSkillData data, AllocatedNode allocated, HullSize hullSize) {
        RadiusUniques.Shaping shaping = RadiusUniques.of(data);
        return shaping.silences(allocated.node().getId()) ? List.of() : nodeParts(data, allocated, hullSize, shaping).all();
    }

    public static NodeParts nodeParts(ShipSkillData data, AllocatedNode allocated, HullSize hullSize) {
        return nodeParts(data, allocated, hullSize, RadiusUniques.of(data));
    }

    public static NodeParts nodeParts(ShipSkillData data, AllocatedNode allocated, HullSize hullSize, RadiusUniques.Shaping shaping) {
        float factor = shaping.effectFactor(allocated.node().getId());
        List<SkillTypeEffect> doctrine = RadiusUniques.boosted(doctrineEffects(data, allocated, hullSize), factor);
        List<SkillTypeEffect> own = RadiusUniques.boosted(ownEffects(data, allocated, hullSize), factor);
        if (isVanillaPassthrough(allocated)) {
            return new NodeParts(own, List.of(), doctrine);
        }
        return new NodeParts(own, subroutineEffects(data, allocated, hullSize), doctrine);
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

    public static List<SkillTypeEffect> appliedEffects(ShipSkillData data, AllocatedNode allocated, HullSize hullSize) {
        List<SkillTypeEffect> applied = ownEffects(data, allocated, hullSize);
        applied.addAll(subroutineEffects(data, allocated, hullSize));
        applied.addAll(doctrineEffects(data, allocated, hullSize));
        return applied;
    }

    private static List<SkillTypeEffect> subroutineEffects(ShipSkillData data, AllocatedNode allocated, HullSize hullSize) {
        List<SkillTypeEffect> applied = new ArrayList<>();
        Item socketed = ItemStore.lookup(data.getSocketedItem(allocated.node().getId()));
        SkillTypeEffect conduit = socketed instanceof Subroutine ? RootConduits.effectAt(data, allocated.node().getId()) : null;
        if (conduit != null && conduit.magnitude() > 0f) {
            applied.add(conduit);
        }
        if (socketed != null && NodeSocketable.fits(socketed, allocated.node())) {
            for (SkillTypeEffect effect : socketed.skillEffects(hullSize)) {
                if (effect.effect() == SpecialSkillEffect.EVERY_AFFINITY_FLAT_PER_EMPTY_SHELL_NODE) {
                    float affinity = effect.magnitude() * EmptyShells.emptyShellCount(data, allocated.node().getId());
                    AffinitySteps.affinities().forEach(type -> applied.add(new SkillTypeEffect(type, affinity)));
                } else if (appliesTo(data, effect.effect())) {
                    applied.add(effect);
                }
            }
        }
        return applied;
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
