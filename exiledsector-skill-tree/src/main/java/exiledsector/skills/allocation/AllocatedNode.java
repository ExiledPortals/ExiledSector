package exiledsector.skills.allocation;

import exiledsector.skills.PlacedNode;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public final class AllocatedNode implements PlacedNode {

    private final SkillNode node;
    private final SkillType effectiveType;
    private SkillType declaredType;

    public AllocatedNode(SkillNode node, SkillType effectiveType) {
        this.node = node;
        this.effectiveType = effectiveType;
    }

    public SkillNode node() {
        return node;
    }

    public SkillType effectiveType() {
        return effectiveType;
    }

    @Override
    public String nodeId() {
        return node.getId();
    }

    @Override
    public String skillTypeId() {
        return effectiveType.getId();
    }

    @Override
    public boolean notable() {
        return effectiveType.getTier() == SkillTier.NOTABLE;
    }

    public static List<AllocatedNode> of(ShipSkillData data) {
        List<AllocatedNode> allocated = new ArrayList<>();
        for (String nodeId : data.getAllocatedNodeIds()) {
            SkillNode node = SkillTree.get(nodeId);
            if (node != null) {
                allocated.add(new AllocatedNode(node, node.resolveEffectiveType(data)));
            }
        }
        return allocated;
    }

    public static AllocatedNode planned(SkillNode node, SkillType option) {
        return new AllocatedNode(node, option != null ? option : node.getType());
    }

    public boolean isRewritten() {
        SkillType ownType = node.getType();
        return effectiveType != ownType && !ownType.offersOption(effectiveType.getId());
    }

    private SkillType declaredType() {
        if (declaredType == null) {
            declaredType = isRewritten() ? effectiveType : node.getType();
        }
        return declaredType;
    }

    List<SkillType> conflictKey() {
        return List.of(declaredType(), effectiveType);
    }

    public boolean isExclusiveWith(SkillType other) {
        SkillType declared = declaredType();
        return declared.isExclusiveWith(other) || (declared != effectiveType && effectiveType.isExclusiveWith(other));
    }

    public boolean isExclusiveWith(AllocatedNode other) {
        SkillType otherDeclared = other.declaredType();
        return isExclusiveWith(otherDeclared) || (otherDeclared != other.effectiveType && isExclusiveWith(other.effectiveType));
    }

    public Set<String> exclusiveHullModIds() {
        Set<String> ids = new LinkedHashSet<>(declaredType().getExclusiveAndOwnHullModIds());
        ids.addAll(effectiveType.getExclusiveAndOwnHullModIds());
        return ids;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof AllocatedNode allocated && Objects.equals(node, allocated.node) && Objects.equals(effectiveType, allocated.effectiveType);
    }

    @Override
    public int hashCode() {
        return Objects.hash(node, effectiveType);
    }

    @Override
    public String toString() {
        return "AllocatedNode[node=" + node + ", effectiveType=" + effectiveType + "]";
    }
}
