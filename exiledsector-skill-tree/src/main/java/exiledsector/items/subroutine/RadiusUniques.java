package exiledsector.items.subroutine;

import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemStore;
import exiledsector.items.custody.SocketedItems;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.subroutine.doctrine.DoctrineLayer;
import exiledsector.items.subroutine.doctrine.DoctrineOverrides;
import exiledsector.modifiers.ModifierLine;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.radius.NodeRadiusCache;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.WeakHashMap;

public final class RadiusUniques {

    public record Boost(float percent, String itemId) {
    }

    public record Shaping(Map<String, String> silencingItemIdByNodeId, Map<String, Boost> boostByNodeId,
                          Map<String, Set<String>> freeEntryNodeIdsBySocketId) {

        static final Shaping NONE = new Shaping(Map.of(), Map.of(), Map.of());

        public Shaping {
            silencingItemIdByNodeId = Map.copyOf(silencingItemIdByNodeId);
            boostByNodeId = Map.copyOf(boostByNodeId);
            freeEntryNodeIdsBySocketId = Collections.unmodifiableMap(new LinkedHashMap<>(freeEntryNodeIdsBySocketId));
        }

        public boolean silences(String nodeId) {
            return silencingItemIdByNodeId.containsKey(nodeId);
        }

        public float effectFactor(String nodeId) {
            Boost boost = silences(nodeId) ? null : boostByNodeId.get(nodeId);
            return boost == null ? 1f : 1f + boost.percent() / 100f;
        }

        public boolean entersFreely(String nodeId) {
            for (Set<String> freeEntryNodeIds : freeEntryNodeIdsBySocketId.values()) {
                if (freeEntryNodeIds.contains(nodeId)) {
                    return true;
                }
            }
            return false;
        }
    }

    private record Cached(int dataRevision, NodeRadiusCache radii, Shaping shaping) {
    }

    private static final Map<ShipSkillData, Cached> CACHE = Collections.synchronizedMap(new WeakHashMap<>());

    private RadiusUniques() {
    }

    public static Shaping of(ShipSkillData data) {
        if (data == null || data.getSocketedItems().isEmpty()) {
            return Shaping.NONE;
        }
        NodeRadiusCache radii = SkillTree.radii();
        Cached cached = CACHE.get(data);
        if (cached != null && cached.dataRevision() == data.revision() && cached.radii() == radii) {
            return cached.shaping();
        }
        Shaping shaping = build(data);
        CACHE.put(data, new Cached(data.revision(), radii, shaping));
        return shaping;
    }

    public static void clearCache() {
        CACHE.clear();
    }

    private static Shaping build(ShipSkillData data) {
        Map<String, String> silenced = new LinkedHashMap<>();
        Map<String, Boost> boosted = new LinkedHashMap<>();
        Map<String, Set<String>> freeEntry = new LinkedHashMap<>();
        for (SocketedItems.Socketed socketed : SocketedItems.inAllocatedSockets(data)) {
            Item item = socketed.item();
            if (!(item instanceof Subroutine)) {
                continue;
            }
            String socketId = socketed.socketNodeId();
            if (EmptyShells.isEmptyShell(item)) {
                EmptyShells.radiusNodeIds(item, socketId).forEach(nodeId -> silenced.putIfAbsent(nodeId, item.id()));
            }
            float smallNodeBoost = magnitudeOf(item, SpecialSkillEffect.RADIUS_SMALL_NODE_EFFECT_PERCENT);
            if (smallNodeBoost != 0f) {
                for (SkillNode node : radiusNodes(item, socketId)) {
                    SkillTier tier = node.getType().getTier();
                    if (tier == SkillTier.NOTABLE) {
                        silenced.putIfAbsent(node.getId(), item.id());
                    } else if (tier == SkillTier.SMALL) {
                        boosted.merge(node.getId(), new Boost(smallNodeBoost, item.id()),
                                (held, added) -> new Boost(held.percent() + added.percent(), held.itemId()));
                    }
                }
            }
            if (magnitudeOf(item, SpecialSkillEffect.RADIUS_NODES_ALLOCATE_UNCONNECTED) != 0f) {
                Set<String> nodeIds = new LinkedHashSet<>();
                for (SkillNode node : radiusNodes(item, socketId)) {
                    if (!node.getId().equals(socketId) && entersFreely(node)) {
                        nodeIds.add(node.getId());
                    }
                }
                freeEntry.put(socketId, Collections.unmodifiableSet(nodeIds));
            }
        }
        if (silenced.isEmpty() && boosted.isEmpty() && freeEntry.isEmpty()) {
            return Shaping.NONE;
        }
        return new Shaping(silenced, boosted, freeEntry);
    }

    private static boolean entersFreely(SkillNode node) {
        SkillTier tier = node.getType().getTier();
        return tier != SkillTier.ROOT && tier != SkillTier.WORMHOLE_EXIT;
    }

    static List<SkillNode> radiusNodes(Item item, String socketId) {
        SubroutineRadius.Footprint footprint = SubroutineRadius.footprint(item, socketId);
        if (footprint == null) {
            return List.of();
        }
        List<SkillNode> nodes = new ArrayList<>();
        for (String nodeId : new TreeSet<>(SkillTree.radii().nodeIdsWithin(footprint.centreNodeId(), footprint.size()))) {
            SkillNode node = SkillTree.get(nodeId);
            if (node != null) {
                nodes.add(node);
            }
        }
        return nodes;
    }

    static float magnitudeOf(Item item, SkillEffect effect) {
        float magnitude = 0f;
        for (SkillTypeEffect skillEffect : item.skillEffects()) {
            if (skillEffect.effect() == effect) {
                magnitude += skillEffect.magnitude();
            }
        }
        return magnitude;
    }

    public static boolean copiesNotables(Item item) {
        return item != null && copiesNotables(item.definition());
    }

    public static boolean copiesNotables(ItemDefinition definition) {
        return carries(definition, SpecialSkillEffect.RADIUS_NOTABLES_COPY_OUTSIDE_NOTABLES);
    }

    public static boolean allowsUnconnected(ItemDefinition definition) {
        return carries(definition, SpecialSkillEffect.RADIUS_NODES_ALLOCATE_UNCONNECTED);
    }

    public static boolean shapesSmallNodes(ItemDefinition definition) {
        return carries(definition, SpecialSkillEffect.RADIUS_SMALL_NODE_EFFECT_PERCENT);
    }

    static boolean carries(ItemDefinition definition, SkillEffect effect) {
        if (definition == null) {
            return false;
        }
        for (PoolEntry entry : definition.prefixes()) {
            for (ModifierLine line : entry.modifier().lines()) {
                if (effect.name().equals(line.effectName())) {
                    return true;
                }
            }
        }
        return false;
    }

    public static List<SkillTypeEffect> boosted(List<SkillTypeEffect> effects, float factor) {
        if (Float.compare(factor, 1f) == 0 || effects.isEmpty()) {
            return effects;
        }
        List<SkillTypeEffect> boosted = new ArrayList<>(effects.size());
        for (SkillTypeEffect effect : effects) {
            boosted.add(effect.effect().statMode() == null ? effect : new SkillTypeEffect(effect.effect(), effect.magnitude() * factor));
        }
        return boosted;
    }

    public static StyledText nodeLine(ShipSkillData data, String nodeId) {
        Shaping shaping = of(data);
        String silencingItemId = shaping.silencingItemIdByNodeId().get(nodeId);
        if (silencingItemId != null) {
            return Translation.msg("socketable.radiusEffect.silenced").arg("item", itemName(silencingItemId)).styled();
        }
        Boost boost = shaping.boostByNodeId().get(nodeId);
        if (boost != null) {
            return Translation.msg("socketable.radiusEffect.boosted").arg("value", boost.percent()).arg("item", itemName(boost.itemId())).styled();
        }
        DoctrineLayer layer = DoctrineOverrides.layer(data);
        String copyId = layer.copyPartner(nodeId);
        if (copyId != null && layer.rewrite(nodeId) == null) {
            return Translation.msg("socketable.chaotic.copied").arg("item", itemName(data.getSocketedItem(layer.socketNodeId()))).styled();
        }
        return null;
    }

    private static String itemName(String itemId) {
        Item item = ItemStore.lookup(itemId);
        return item == null ? itemId : item.name();
    }
}
