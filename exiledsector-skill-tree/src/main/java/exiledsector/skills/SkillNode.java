package exiledsector.skills;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.i18n.Style;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.subroutine.doctrine.DoctrineOverrides;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.layout.TreeNode;
import exiledsector.skills.tags.SkillTags;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

public class SkillNode extends TreeNode {

    private final SkillType type;
    private final Map<SkillType, Set<String>> effectiveTagsByOption = new ConcurrentHashMap<>();
    private volatile Set<String> ownEffectiveTags;

    public SkillNode(String id, SkillType type, List<String> connectedNodeIds, float offsetX, float offsetY) {
        this(id, type, connectedNodeIds, offsetX, offsetY, SkillNodeDecoration.NONE);
    }

    public SkillNode(String id, SkillType type, List<String> connectedNodeIds, float offsetX, float offsetY, SkillNodeDecoration decoration) {
        this(id, type, connectedNodeIds, offsetX, offsetY, decoration, Collections.emptyList());
    }

    public SkillNode(String id, SkillType type, List<String> connectedNodeIds, float offsetX, float offsetY,
                     SkillNodeDecoration decoration, List<String> tags) {
        super(id, connectedNodeIds == null ? Collections.emptyList() : connectedNodeIds, offsetX, offsetY, decoration, SkillTags.treeTags(tags));
        this.type = type;
    }

    @Override
    public SkillTier getTier() {
        return type.getTier();
    }

    public SkillType getType() {
        return type;
    }

    @Override
    public String getDisplayName() {
        return type.getDisplayName();
    }

    @Override
    public String getIconPath() {
        return type.getIconPath();
    }

    public static NodeDescription describeMechanics(SkillType type, HullSize hullSize) {
        return describeMechanics(type, hullSize, false);
    }

    public static NodeDescription describeMechanics(SkillType type, HullSize hullSize, boolean integrated) {
        return describeMechanics(type, hullSize, integrated, KnownHullMods::knownByPlayer);
    }

    public static NodeDescription describeMechanics(SkillType type, HullSize hullSize, boolean integrated, Predicate<String> listsConflictingHullMod) {
        List<DescriptionLine> effects = describeEffects(type, hullSize, integrated);

        List<SkillTypeEffect> described = describedEffects(type, hullSize, integrated);
        List<DescriptionLine> details = new ArrayList<>();
        for (SkillTypeEffect effect : described) {
            addLine(details, effect.effect().deallocationWarning(effect.magnitude()), false);
        }
        for (String tag : type.getTags()) {
            if (SkillTags.isHullRequirement(tag)) {
                addLine(details, Translation.styled("node.requires." + tag), false);
            }
        }
        addLine(details, describeHullSizes(type), false);
        addLine(details, describeExclusivity(type, listsConflictingHullMod), false);
        return new NodeDescription(effects, details);
    }

    public static List<DescriptionLine> describeEffects(SkillType type, HullSize hullSize) {
        return describeEffects(type, hullSize, false);
    }

    public static List<DescriptionLine> describeEffects(SkillType type, HullSize hullSize, boolean integrated) {
        return describeEffects(type, hullSize, integrated, true);
    }

    public static List<DescriptionLine> searchableEffects(SkillType type, HullSize hullSize) {
        return describeEffects(type, hullSize, false, false);
    }

    private static List<DescriptionLine> describeEffects(SkillType type, HullSize hullSize, boolean integrated, boolean showsReservations) {
        List<DescriptionLine> effects = effectLines(describedEffects(type, hullSize, integrated), hullSize, showsReservations);
        if (type.getVanillaHullModId() != null) {
            for (StyledText line : VanillaHullModLines.describe(type.getVanillaHullModId(), hullSize)) {
                addLine(effects, line, false);
            }
        }
        for (StyledText line : type.getEffectTextLines(integrated)) {
            addLine(effects, line, false);
        }
        addLine(effects, describeTemporaryDuration(type), false);
        return effects;
    }

    private static List<DescriptionLine> effectLines(List<SkillTypeEffect> described, HullSize hullSize, boolean showsReservations) {
        List<DescriptionLine> lines = new ArrayList<>();
        for (DescribedEffects.Line line : DescribedEffects.of(described, hullSize, showsReservations)) {
            addLine(lines, line.text(), line.effect().effect().invertsDescriptionColours());
        }
        return lines;
    }

    private static List<SkillTypeEffect> describedEffects(SkillType type, HullSize hullSize, boolean integrated) {
        boolean showIntegrated = integrated && type.isIntegrable();
        List<SkillTypeEffect> baseEffects = showIntegrated ? type.getIntegratedEffects().effects() : type.getEffects();
        if (hullSize == null) {
            return baseEffects;
        }
        List<SkillTypeEffect> hullSizedEffects = new ArrayList<>();
        HullSizeSkillEffect.addNonZero(hullSizedEffects, type.hullSizeEffects(showIntegrated), hullSize);
        return EffectLineOrder.withHullSizedUpsidesFirst(baseEffects, hullSizedEffects);
    }

    private static void addLine(List<DescriptionLine> lines, StyledText text, boolean lowerIsBetter) {
        if (text != null) {
            lines.add(new DescriptionLine(text, lowerIsBetter));
        }
    }

    private static StyledText describeTemporaryDuration(SkillType type) {
        Float seconds = type.getTemporaryAfterDeploymentSeconds();
        if (seconds == null) {
            return null;
        }
        return Translation.msg("node.temporary").arg("seconds", seconds).styled();
    }

    private static StyledText describeHullSizes(SkillType type) {
        Set<HullSize> hullSizes = type.getRequiredHullSizes();
        if (hullSizes.isEmpty()) {
            return null;
        }
        List<StyledText> names = new ArrayList<>();
        for (HullSize hullSize : hullSizes) {
            names.add(StyledText.of(ShipHullSizes.displayName(hullSize)));
        }
        return Translation.msg("node.hullSizes").count(hullSizes.size()).arg("hullSizes", Translation.list(names)).styled();
    }

    public static StyledText describeItemCost(SkillItemCost itemCost, Style style) {
        if (itemCost == null) {
            return null;
        }
        String costText = Translation.msg("node.itemCost").arg("quantity", itemCost.formattedQuantity()).arg("item", itemCost.itemName()).text();
        return style == null ? StyledText.of(costText) : StyledText.styled(costText, style);
    }

    private static StyledText describeExclusivity(SkillType type, Predicate<String> listsConflictingHullMod) {
        Set<String> hullModNames = new LinkedHashSet<>();
        for (String hullModId : type.getExclusiveAndOwnHullModIds()) {
            if (!type.getOwnHullModIds().contains(hullModId) && !listsConflictingHullMod.test(hullModId)) {
                continue;
            }
            String name = HullModNames.loadedDisplayName(hullModId);
            if (name != null) {
                hullModNames.add(name);
            }
        }
        Set<String> nodeNames = new LinkedHashSet<>();
        for (String skillTypeId : type.getExclusiveSkillTypeIds()) {
            if (SkillTree.getType(skillTypeId) == null) {
                nodeNames.add(skillTypeId);
            }
        }
        for (SkillType other : SkillTree.getAllTypes().values()) {
            if (other != type && type.isExclusiveWith(other)) {
                nodeNames.add(other.getDisplayName());
            }
        }

        List<StyledText> lines = new ArrayList<>();
        if (!hullModNames.isEmpty()) {
            lines.add(exclusivityList("node.exclusive.hullmods", Style.HULLMOD, hullModNames));
        }
        if (!nodeNames.isEmpty()) {
            lines.add(exclusivityList("node.exclusive.nodes", Style.NODE, nodeNames));
        }
        return lines.isEmpty() ? null : StyledText.join(StyledText.of("\n\n"), lines);
    }

    private static StyledText exclusivityList(String key, Style style, Set<String> names) {
        List<StyledText> lines = new ArrayList<>();
        lines.add(Translation.msg(key).count(names.size()).styled());
        for (String name : names) {
            lines.add(Translation.msg("node.exclusive.item").arg("name", StyledText.styled(name, style)).styled());
        }
        return StyledText.join(StyledText.of("\n"), lines);
    }

    public SkillType resolveEffectiveType(ShipSkillData data) {
        SkillType rewritten = DoctrineOverrides.replacementType(data, this);
        return rewritten != null ? rewritten : resolveBaseType(data);
    }

    public boolean offersOptions(ShipSkillData data) {
        return type.isChoice() && DoctrineOverrides.replacementType(data, this) == null;
    }

    public SkillType resolveBaseType(ShipSkillData data) {
        if (!type.isChoice()) return HullForms.formOf(type, data);
        SkillType chosen = NodeEligibility.validOption(type, data.getChoiceSelection(getId()));
        return chosen != null ? chosen : type;
    }

    public Set<String> effectiveTags(ShipSkillData data) {
        return effectiveTags(data == null ? null : resolveEffectiveType(data));
    }

    public Set<String> effectiveTags(SkillType chosenOption) {
        if (chosenOption != null) {
            boolean registeredOption = SkillTree.getType(chosenOption.getId()) == chosenOption;
            return registeredOption ? effectiveTagsByOption.computeIfAbsent(chosenOption, this::combinedTags) : combinedTags(chosenOption);
        }
        Set<String> tags = ownEffectiveTags;
        if (tags == null) {
            tags = combinedTags(null);
            ownEffectiveTags = tags;
        }
        return tags;
    }

    private Set<String> combinedTags(SkillType chosenOption) {
        Set<String> combined = new LinkedHashSet<>(getTags());
        combined.addAll(type.getTags());
        if (chosenOption != null) {
            combined.addAll(chosenOption.getTags());
        }
        return Collections.unmodifiableSet(combined);
    }

    public SkillNode withoutConnectionsTo(Set<String> removedNodeIds) {
        List<String> kept = getConnectedNodeIds().stream().filter(id -> !removedNodeIds.contains(id)).toList();
        if (kept.size() == getConnectedNodeIds().size()) {
            return this;
        }
        return new SkillNode(getId(), type, kept, getX(), getY(), getDecoration(), getTags());
    }
}
