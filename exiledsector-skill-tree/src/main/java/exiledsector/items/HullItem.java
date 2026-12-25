package exiledsector.items;

import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.custody.SocketLimits;
import exiledsector.items.custody.SocketPeers;
import exiledsector.items.custody.SystemSwapSockets;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.modifier.SlottedLine;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.skills.radius.RadiusSize;
import exiledsector.skills.tags.NodeRequirements;
import exiledsector.skills.tags.ShipProfile;

import java.util.ArrayList;
import java.util.List;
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
        return NodeSocketable.super.canSocketInto(socket) && hullItemType() != null;
    }

    protected HullItemType socketLimitType() {
        return hullItemType();
    }

    protected List<SocketPeers.Limit> ownSocketLimits() {
        return List.of();
    }

    @Override
    public final List<SocketPeers.Limit> socketLimits() {
        List<SocketPeers.Limit> limits = new ArrayList<>(3);
        HullItemType type = socketLimitType();
        if (type != null && type.limitsSocketsPerShip()) {
            limits.add(typeLimit(type));
        }
        limits.addAll(ownSocketLimits());
        ItemDefinition definition = definition();
        if (definition != null && definition.limitsSocketsPerShip()) {
            limits.add(new SocketPeers.Limit(definition.id(), definition.socketLimit(),
                    () -> UseVerdict.refused("socketable.socket.definitionLimit").with("limit", String.valueOf(definition.socketLimit()))));
        }
        return limits;
    }

    private static SocketPeers.Limit typeLimit(HullItemType type) {
        if (type.isSection()) {
            return new SocketPeers.Limit(type, type.socketLimitPerShip(),
                    () -> UseVerdict.refused("socketable.socket.sectionLimit").with("section", type.displayName()));
        }
        return new SocketPeers.Limit(type, type.socketLimitPerShip(), () -> UseVerdict.refused("socketable.socket.typeLimit").with("noun", type.noun()));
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

    @Override
    public final UseVerdict socketRefusal(String socketNodeId, ShipSkillData shipData, Supplier<ShipProfile> fit) {
        UseVerdict limitRefusal = SocketLimits.refusal(this, socketNodeId, shipData.getSocketedItems());
        if (!limitRefusal.allowed()) {
            return limitRefusal;
        }
        ShipProfile profile = fit.get();
        UseVerdict swapRefusal = SystemSwapSockets.refusal(this, socketNodeId, shipData, profile == null ? null : profile.hullSize());
        if (!swapRefusal.allowed() || !hasRequirement()) {
            return swapRefusal;
        }
        String unmetRequirement = unmetRequirement(profile);
        return unmetRequirement == null ? UseVerdict.ALLOW
                : UseVerdict.refused("framework.transfer.needs").with("requirement", requirementText(unmetRequirement));
    }

    public RadiusSize radiusSize() {
        return null;
    }

    public String radiusFactionId() {
        return null;
    }

    public final HullItemType section() {
        HullItemType type = hullItemType();
        return type != null && type.isSection() ? type : null;
    }

    protected final void addKindEffect(List<SlottedLine> lines, StyledText effectLine, boolean withRollRanges) {
        SlottedLine caption = withRollRanges ? kindEffectCaption(null) : null;
        if (caption != null) {
            lines.add(caption);
        }
        lines.add(new SlottedLine(effectLine));
    }
}
