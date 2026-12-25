package exiledsector.items;

import exiledsector.items.custody.SocketPeers;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.tags.ShipProfile;

import java.util.List;
import java.util.function.Supplier;

public interface NodeSocketable {

    boolean heldBy(SkillTier tier);

    default boolean canSocketInto(SkillNode socket) {
        return socket != null && heldBy(socket.getType().getTier());
    }

    List<SocketPeers.Limit> socketLimits();

    UseVerdict socketRefusal(String socketNodeId, ShipSkillData shipData, Supplier<ShipProfile> fit);

    static boolean fits(Item item, SkillNode socket) {
        return item instanceof NodeSocketable socketable && socketable.canSocketInto(socket);
    }
}
