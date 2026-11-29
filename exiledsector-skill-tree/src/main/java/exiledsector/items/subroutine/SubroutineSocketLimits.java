package exiledsector.items.subroutine;

import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;
import exiledsector.items.UseVerdict;
import exiledsector.items.custody.SocketPeers;
import exiledsector.items.drop.NpcItems;
import exiledsector.skills.ShipSkillData;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class SubroutineSocketLimits {

    private static final Logger LOG = Logger.getLogger(SubroutineSocketLimits.class);

    private SubroutineSocketLimits() {
    }

    public static UseVerdict refusal(Item item, String socketNodeId, Map<String, String> socketedItemIds) {
        if (item == null) {
            return UseVerdict.ALLOW;
        }
        SocketPeers.Limit reached = reachedLimit(item.definition(), item.id(), socketNodeId, socketedItemIds, SubroutineSocketLimits::definitionOf);
        return reached == null ? UseVerdict.ALLOW : reached.refusal().get();
    }

    public static boolean limitReached(Item item, String socketNodeId, Map<String, String> socketedItemIds) {
        return item != null && reachedLimit(item.definition(), item.id(), socketNodeId, socketedItemIds, SubroutineSocketLimits::definitionOf) != null;
    }

    public static boolean limitReached(ItemDefinition definition, String socketNodeId, Map<String, String> socketedItemIds) {
        return reachedLimit(definition, null, socketNodeId, socketedItemIds, SubroutineSocketLimits::definitionOf) != null;
    }

    static SocketPeers.Limit reachedLimit(ItemDefinition definition, String itemId, String socketNodeId, Map<String, String> socketedItemIds,
                                           Function<String, ItemDefinition> definitionLookup) {
        return SocketPeers.reachedLimit(limitsOf(definition), itemId, socketNodeId, socketedItemIds,
                socketedItemId -> limitsOf(definitionLookup.apply(socketedItemId)));
    }

    public static List<Item> unsocketExtras(Map<String, ShipSkillData> shipDataById, ItemStore store) {
        List<Item> unsocketedItems = SocketPeers.unsocketPastLimits(shipDataById, store, item -> limitsOf(item.definition()));
        if (!unsocketedItems.isEmpty()) {
            LOG.info("[ExiledSector] Returned " + unsocketedItems.size() + " subroutines to storage that went past a per-ship limit: "
                    + unsocketedItems.stream().map(Item::definitionId).toList());
        }
        return unsocketedItems;
    }

    private static List<SocketPeers.Limit> limitsOf(ItemDefinition definition) {
        SubroutineKind ownKind = kindOf(definition);
        SubroutineKind kind = ownKind == SubroutineKind.UNIQUE && RadiusUniques.copiesNotables(definition) ? SubroutineKind.DOCTRINE : ownKind;
        List<SocketPeers.Limit> limits = new ArrayList<>(2);
        if (kind != null && kind.limitsSocketsPerShip()) {
            limits.add(new SocketPeers.Limit(kind, kind.socketLimitPerShip(),
                    () -> UseVerdict.refused("socketable.socket.kindLimit").with("limit", String.valueOf(kind.socketLimitPerShip()))));
        }
        if (definition != null && definition.limitsSocketsPerShip()) {
            limits.add(new SocketPeers.Limit(definition.id(), definition.socketLimit(),
                    () -> UseVerdict.refused("socketable.socket.definitionLimit").with("limit", String.valueOf(definition.socketLimit()))));
        }
        return limits;
    }

    static ItemDefinition definitionOf(String itemId) {
        if (NpcItems.isNpcId(itemId)) {
            ItemData npcItem = NpcItems.item(itemId);
            return npcItem == null ? null : npcItem.definition();
        }
        Item ownedItem = ItemStore.lookup(itemId);
        return ownedItem == null ? null : ownedItem.definition();
    }

    private static SubroutineKind kindOf(ItemDefinition definition) {
        return definition == null || definition.type() != ItemType.SUBROUTINE ? null : SubroutineKind.of(definition);
    }
}
