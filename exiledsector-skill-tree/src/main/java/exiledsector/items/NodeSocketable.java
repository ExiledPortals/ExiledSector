package exiledsector.items;

import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;

public interface NodeSocketable {

    boolean heldBy(SkillTier tier);

    default boolean canSocketInto(SkillNode socket) {
        return socket != null && heldBy(socket.getType().getTier());
    }

    static boolean fits(Item item, SkillNode socket) {
        return item instanceof NodeSocketable socketable && socketable.canSocketInto(socket);
    }
}
