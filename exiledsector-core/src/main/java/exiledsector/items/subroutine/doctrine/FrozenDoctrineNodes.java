package exiledsector.items.subroutine.doctrine;

import exiledsector.items.modifier.RolledModifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class FrozenDoctrineNodes {

    private Map<String, List<String>> replacementPools;
    private Map<String, List<RolledModifier>> augmentModifiers;
    private List<String> copySourceNodeIds;

    public FrozenDoctrineNodes copy() {
        FrozenDoctrineNodes copy = new FrozenDoctrineNodes();
        if (replacementPools != null) {
            copy.replacementPools = new LinkedHashMap<>();
            replacementPools.forEach((tierId, typeIds) -> copy.replacementPools.put(tierId, new ArrayList<>(typeIds)));
        }
        if (augmentModifiers != null) {
            copy.augmentModifiers = new LinkedHashMap<>();
            augmentModifiers.forEach((nodeId, modifiers) -> copy.augmentModifiers.put(nodeId, new ArrayList<>(modifiers)));
        }
        if (copySourceNodeIds != null) {
            copy.copySourceNodeIds = new ArrayList<>(copySourceNodeIds);
        }
        return copy;
    }

    public boolean isEmpty() {
        return (replacementPools == null || replacementPools.isEmpty()) && (augmentModifiers == null || augmentModifiers.isEmpty())
                && copySourceNodeIds == null;
    }

    public Map<String, List<String>> replacementPools() {
        return replacementPools == null ? Map.of() : Collections.unmodifiableMap(replacementPools);
    }

    public void freezeReplacementPool(String tierId, List<String> typeIds) {
        if (replacementPools == null) {
            replacementPools = new LinkedHashMap<>();
        }
        replacementPools.put(tierId, new ArrayList<>(typeIds));
    }

    public Map<String, List<RolledModifier>> augmentModifiers() {
        return augmentModifiers == null ? Map.of() : Collections.unmodifiableMap(augmentModifiers);
    }

    public List<String> copySourceNodeIds() {
        return copySourceNodeIds == null ? null : Collections.unmodifiableList(copySourceNodeIds);
    }

    public void freezeCopySources(List<String> nodeIds) {
        copySourceNodeIds = new ArrayList<>(nodeIds);
    }

    public void freezeAugment(String nodeId, List<RolledModifier> modifiers) {
        if (augmentModifiers == null) {
            augmentModifiers = new LinkedHashMap<>();
        }
        augmentModifiers.put(nodeId, new ArrayList<>(modifiers));
    }
}
