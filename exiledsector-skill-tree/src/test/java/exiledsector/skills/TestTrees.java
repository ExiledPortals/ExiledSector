package exiledsector.skills;

import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.radius.NodeRadii;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.StartingRoots;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;

public final class TestTrees {

    private TestTrees() {
    }

    public static void clear() {
        SkillTree.clearNodes();
        SkillTree.clearTypes();
    }

    public static SkillType.Builder type(String id, SkillTier tier) {
        return new SkillType.Builder(id, id + " name", "a.png", tier);
    }

    public static SkillType.Builder type(String id, String displayName, SkillTier tier) {
        return new SkillType.Builder(id, displayName, "a.png", tier);
    }

    public static SkillType typeWithEffect(String id, String displayName, SkillTier tier, SkillEffect effect, float magnitude) {
        return type(id, displayName, tier).effects(List.of(new SkillTypeEffect(effect, magnitude))).build();
    }

    public static SkillType registered(SkillType type) {
        SkillTree.registerType(type);
        return type;
    }

    public static SkillNode node(String id, SkillType type, String... connectedTo) {
        SkillNode node = new SkillNode(id, type, List.of(connectedTo), 0f, 0f, SkillNodeDecoration.NONE, List.of());
        SkillTree.register(node);
        return node;
    }

    public static SkillNode node(String id, SkillTier tier, String... connectedTo) {
        return node(id, type(id + "_type", tier).build(), connectedTo);
    }

    public static SkillNode unregistered(String id, SkillType type, String... connectedTo) {
        return new SkillNode(id, type, List.of(connectedTo), 0f, 0f, SkillNodeDecoration.NONE, List.of());
    }

    public static SkillNode unregistered(String id, SkillType type, List<String> nodeTags, String... connectedTo) {
        return new SkillNode(id, type, List.of(connectedTo), 0f, 0f, SkillNodeDecoration.NONE, nodeTags);
    }

    public static SkillNode placedUnregistered(String id, SkillType type, float x, float y, String... connectedTo) {
        return new SkillNode(id, type, List.of(connectedTo), x, y, SkillNodeDecoration.NONE, List.of());
    }

    public static SkillNode placedUnregistered(String id, SkillType type, float x, float y, List<String> nodeTags, String... connectedTo) {
        return new SkillNode(id, type, List.of(connectedTo), x, y, SkillNodeDecoration.NONE, nodeTags);
    }

    public static SkillNode wormhole(String id, SkillType type, String pairedWith, String... connectedTo) {
        return new SkillNode(id, type, List.of(connectedTo), 0f, 0f, wormholeTo(pairedWith), List.of());
    }

    public static SkillNode wormhole(String id, SkillType type, String pairedWith, List<String> nodeTags, String... connectedTo) {
        return new SkillNode(id, type, List.of(connectedTo), 0f, 0f, wormholeTo(pairedWith), nodeTags);
    }

    public static SkillNodeDecoration wormholeTo(String pairedNodeId) {
        return new SkillNodeDecoration(null, null, null, null, pairedNodeId);
    }

    public static SkillNode root(String id, String displayName) {
        return node(id, type(id + "_type", displayName, SkillTier.ROOT).build());
    }

    public static SkillNode placed(String id, String typeId, float x, float y) {
        SkillNode node = new SkillNode(id, SkillTree.getType(typeId), List.of(), x, y, SkillNodeDecoration.NONE, List.of());
        SkillTree.register(node);
        return node;
    }

    public static SkillNode placed(String id, SkillType type, float x, float y, String... connectedTo) {
        SkillNode node = new SkillNode(id, type, List.of(connectedTo), x, y, SkillNodeDecoration.NONE, List.of());
        SkillTree.register(node);
        return node;
    }

    public static void standardRadii() throws JSONException {
        NodeRadii.register(new JSONObject("{ \"large\": 350, \"extra_large\": 450 }"));
    }

    public static SkillNode small(String id, String... connectedTo) {
        return node(id, SkillTier.SMALL, connectedTo);
    }

    public static SkillNode taggedNode(String id, SkillTier tier, String tag, String... connectedTo) {
        SkillNode node = new SkillNode(id, type(id + "_type", tier).build(), List.of(connectedTo), 0f, 0f, SkillNodeDecoration.NONE, List.of(tag));
        SkillTree.register(node);
        return node;
    }

    public static ShipSkillData allocated(SkillNode root, SkillNode... nodes) {
        ShipSkillData data = new ShipSkillData();
        StartingRoots.choose(data, root);
        for (SkillNode node : nodes) {
            ShipTrees.allocate(data, node, 0);
            data.incrementLevel();
        }
        return data;
    }
}
