package exiledsector.items;

import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.custody.SocketPeers;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.modifier.SlottedLine;
import exiledsector.skills.AllocatedNode;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SocketedItem;
import exiledsector.skills.radius.RadiusSize;
import exiledsector.skills.tags.NodeRequirements;
import exiledsector.skills.tags.ShipProfile;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public abstract class HullItem extends Item implements NodeSocketable {

    protected HullItem(String id, String definitionId, long seed, List<RolledModifier> explicitModifiers) {
        super(id, definitionId, seed, explicitModifiers);
    }

    protected HullItem(Item source) {
        super(source);
    }

    @Override
    public final ItemType type() {
        return ItemType.HULL_ITEM;
    }

    @Override
    public boolean canSocketInto(SkillNode socket) {
        return socket != null && socket.getType().getTier() == SkillTier.SOCKET && hullItemType() != null;
    }

    public HullItemType socketLimitType() {
        return hullItemType();
    }

    public List<SocketPeers.Limit> ownSocketLimits() {
        return List.of();
    }

    public List<String> requirementTags() {
        HullItemType type = hullItemType();
        return type == null || type.requirementTag() == null ? List.of() : List.of(type.requirementTag());
    }

    public final boolean hasRequirement() {
        return !requirementTags().isEmpty();
    }

    public final String unmetRequirement(ShipProfile fit) {
        List<String> requirementTags = requirementTags();
        return fit == null || requirementTags.isEmpty() ? null : NodeRequirements.firstUnmet(requirementTags, fit);
    }

    public static String requirementText(String requirementTag) {
        return Translation.text("framework.requirement." + requirementTag);
    }

    public final UseVerdict socketRefusal(String socketNodeId, Map<String, String> socketedItemIds, Supplier<ShipProfile> fit) {
        UseVerdict limitRefusal = HullItemSocketLimits.refusal(this, socketNodeId, socketedItemIds);
        if (!limitRefusal.allowed() || !hasRequirement()) {
            return limitRefusal;
        }
        String unmetRequirement = unmetRequirement(fit.get());
        return unmetRequirement == null ? UseVerdict.ALLOW
                : UseVerdict.refused("framework.transfer.needs").with("requirement", requirementText(unmetRequirement));
    }

    public RadiusSize radiusSize() {
        return null;
    }

    public String radiusFactionId() {
        return null;
    }

    public String socketCategory() {
        return SocketedItem.SUBROUTINE;
    }

    public String socketSlotId(AllocatedNode socket) {
        return socket.node().getId();
    }

    public String socketTargetSlotId() {
        return null;
    }

    protected final void addKindEffect(List<SlottedLine> lines, StyledText effectLine, boolean withRollRanges) {
        SlottedLine caption = withRollRanges ? kindEffectCaption(null) : null;
        if (caption != null) {
            lines.add(caption);
        }
        lines.add(new SlottedLine(effectLine));
    }
}
