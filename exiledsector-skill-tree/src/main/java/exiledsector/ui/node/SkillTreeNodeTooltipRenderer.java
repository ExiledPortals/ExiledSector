package exiledsector.ui.node;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.DockedStorage;
import exiledsector.i18n.Style;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.HullItem;
import exiledsector.skills.DescriptionLine;
import exiledsector.skills.integration.IntegrationLines;
import exiledsector.skills.AiSubsystemAccess;
import exiledsector.skills.ShipFacts;
import exiledsector.effectsource.module.ModuleShareSetting;
import exiledsector.effectsource.module.ModuleTrees;
import exiledsector.effectsource.PlayerShipFacts;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.skills.allocation.AllocationCheck;
import exiledsector.skills.allocation.CostItems;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.shiptree.ItemCostLedger;
import exiledsector.skills.hullmod.KnownHullMods;
import exiledsector.skills.LogisticsNodes;
import exiledsector.skills.ModuleShareExtent;
import exiledsector.skills.NodeDescription;
import exiledsector.skills.allocation.NodeEligibility;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTreeLinks;
import exiledsector.skills.allocation.SkillItemCost;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.TypeAffinity;
import exiledsector.skills.tags.ModCredit;
import exiledsector.skills.tags.ThemeTagLine;
import exiledsector.items.subroutine.RadiusUniques;
import exiledsector.items.doctrine.DoctrineOverrides;
import exiledsector.items.doctrine.DoctrineRewrite;
import exiledsector.items.doctrine.DoctrineText;
import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.items.subroutine.Subroutine;
import exiledsector.items.SocketedHullItemRequirements;
import exiledsector.items.subroutine.NodeGrantStatus;
import exiledsector.items.anchor.WormholeAnchor;
import exiledsector.ui.SkillTreePanelStyle;
import exiledsector.ui.tooltip.SkillTreeTooltipTable;
import exiledsector.ui.tooltip.TooltipExpansion;
import exiledsector.ui.tooltip.TooltipTable;
import exiledsector.ui.tooltip.TooltipText;
import exiledsector.ui.codex.ItemCodex;
import exiledsector.ui.util.TextLabel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;

import static exiledsector.ui.SkillTreePanelStyle.TOOLTIP_BODY_COLOR;
import static exiledsector.ui.SkillTreePanelStyle.TOOLTIP_TITLE_COLOR;

final class SkillTreeNodeTooltipRenderer {

    private static final float TOOLTIP_MAX_TEXT_HEIGHT = 800f;

    private final FleetMemberAPI fleetMember;
    private final SkillTreePanelStyle panelStyle;
    private final BooleanSupplier planning;
    private final Function<SkillNode, IntegrationLines.TemplateMark> templateMark;
    private final Function<String, List<String>> shipsSkippingNode;
    private final TooltipText tooltipText = SkillTreePanelStyle.tooltipText();
    private final Map<String, TextLabel> tooltipTitles = new HashMap<>();
    private final Map<String, TextLabel> tooltipBodies = new HashMap<>();
    private final Map<String, TextLabel> typeTooltipTitles = new HashMap<>();
    private final Map<String, TextLabel> typeTooltipBodies = new HashMap<>();
    private final Map<String, TextLabel> affinitySections = new HashMap<>();
    private final Map<String, TextLabel> integrationSections = new HashMap<>();
    private final Map<String, TextLabel> detailSections = new HashMap<>();
    private final Map<TextLabel, List<TextLabel>> bodySections = new HashMap<>();
    private final Map<TextLabel, Boolean> expandableBodies = new HashMap<>();
    private final Map<Boolean, TextLabel> footers = new HashMap<>();
    private final Map<String, TextLabel> flavours = new HashMap<>();
    private final Map<String, List<SkillTreeTooltipTable>> tablesByType = new HashMap<>();
    private final Map<String, List<SkillTreeTooltipTable>> shipTablesByType = new HashMap<>();
    private int shipTablesStatsRevision = -1;
    private String hoveredCostKey;
    private float hoveredItemsHeld;

    record ItemCostLine(SkillItemCost cost, Style style) {

        StyledText text() {
            return SkillNode.describeItemCost(cost, style);
        }
    }

    record LogisticsStatus(int used, int cap, boolean allocated, boolean changesAllowed) {

        static LogisticsStatus of(SkillType effectiveType, boolean allocated, AllocationCheck gate) {
            NodeEligibility.LogisticsRule rule = gate.logisticsRule();
            if (rule == null || !LogisticsNodes.isLogistics(effectiveType)) {
                return null;
            }
            return new LogisticsStatus(gate.allocatedLogisticsNodes(), rule.cap(), allocated, rule.changesAllowed());
        }

        List<StyledText> lines() {
            StyledText countLine = Translation.msg("node.logistics.count").arg("used", used).arg("cap", cap).styled();
            if (!allocated || changesAllowed) {
                return List.of(countLine);
            }
            return List.of(countLine, StyledText.styled(Translation.text("node.logistics.removeUndocked"), Style.BAD));
        }
    }

    SkillTreeNodeTooltipRenderer(FleetMemberAPI fleetMember, SkillTreePanelStyle panelStyle, BooleanSupplier planning,
                                 Function<SkillNode, IntegrationLines.TemplateMark> templateMark,
                                 Function<String, List<String>> shipsSkippingNode) {
        this.fleetMember = fleetMember;
        this.panelStyle = panelStyle;
        this.planning = planning;
        this.templateMark = templateMark;
        this.shipsSkippingNode = shipsSkippingNode;
    }

    void renderTooltip(SkillNode node, NodeAllocator.Snapshot allocation, String tooltipWarning, float mouseX, float mouseY, float alphaMult) {
        if (!tooltipText.fontsLoaded()) return;

        ShipSkillData skillData = allocation.skillData();
        SkillType effectiveType = node.resolveEffectiveType(skillData);
        boolean hidden = allocation.isHidden(node);
        boolean showChoiceHint = effectiveType == node.getType() && effectiveType.isChoice()
                && effectiveType.getFlavourText() == null;
        boolean expanded = TooltipExpansion.isExpanded();
        boolean allocatedSocket = node.getType().getTier().holdsItem() && skillData.isAllocated(node.getId());
        Item socketed = allocatedSocket ? ItemStore.lookup(skillData.getSocketedItem(node.getId())) : null;
        ItemCostLine costLine = hidden || socketed != null ? null : itemCostLine(node, null, allocation);
        String refusalReason = withoutItemCostRefusal(allocation.refusalReason(node), costLine, () -> allocation.gate().allocation(node));
        List<NodeGrantStatus> socketGrantStatuses = socketed instanceof Subroutine ? allocation.nodeGrantStatuses(node.getId()) : List.of();
        String unmetHullItemRequirement = socketed instanceof HullItem hullItem && hullItem.hasRequirement()
                ? SocketedHullItemRequirements.unmetRequirement(skillData, fleetMember.getVariant(), node.getId()) : null;
        List<String> skippingShips = skillData.isAllocated(node.getId()) ? shipsSkippingNode.apply(node.getId()) : List.of();
        boolean affinityTooltip = TypeAffinity.of(effectiveType) != null;
        boolean shipStateTooltip = socketed instanceof WormholeAnchor || affinityTooltip;
        Object shipState = shipStateTooltip ? skillData : "";
        int shipStateRevision = shipStateTooltip ? skillData.revision() : 0;
        Item grantingItem = hidden ? null : grantingItem(node, allocation);
        DoctrineRewrite rewrite = hidden ? null : DoctrineOverrides.rewrite(skillData, node.getId());
        StyledText radiusLine = hidden || socketed != null ? null : RadiusUniques.nodeLine(skillData, node.getId());
        LogisticsStatus logistics = hidden || socketed != null ? null : LogisticsStatus.of(effectiveType, skillData.isAllocated(node.getId()),
                allocation.gate());
        IntegrationLines.State integration = integrationState(skillData, node);
        AiSubsystemLines aiSubsystemLines = hidden ? AiSubsystemLines.NONE : AiSubsystemLines.of(node, skillData, aiSubsystemAccess(skillData));
        boolean previewsIntegration = !hidden && !showChoiceHint && socketed == null;
        List<Object> signature = List.of(effectiveType.getId(), hidden, showChoiceHint, expanded, allocatedSocket,
                socketed == null ? "" : socketed.id(), refusalReason == null ? "" : refusalReason, shipState, shipStateRevision,
                rewrite == null ? "" : rewrite, radiusLine == null ? "" : radiusLine, tooltipWarning == null ? "" : tooltipWarning,
                socketGrantStatuses, grantingItem == null ? "" : grantingItem.id(), costLine == null ? "" : costLine, logistics == null ? "" : logistics,
                integration, aiSubsystemLines, unmetHullItemRequirement == null ? "" : unmetHullItemRequirement, skippingShips);

        TextLabel title = tooltipTitles.computeIfAbsent(node.getId(), id -> titleLabel()).refresh(signature, label -> {
            if (socketed != null) {
                label.setColor(socketed.rarity().color()).setWrapped(socketed.name(), tooltipText.nodeMaxTextWidth(), TOOLTIP_MAX_TEXT_HEIGHT);
            } else {
                label.setColor(TOOLTIP_TITLE_COLOR).setWrapped(titleText(effectiveType, hidden), tooltipText.nodeMaxTextWidth(), TOOLTIP_MAX_TEXT_HEIGHT);
            }
        });
        TextLabel body = body(tooltipBodies, node.getId(), signature,
                () -> describe(node, skillData, effectiveType, hidden, showChoiceHint, socketed, socketGrantStatuses, expanded)
                        .withEffects(doctrineLines(rewrite))
                        .withEffect(radiusLine)
                        .withEffect(grantLine(grantingItem))
                        .withLeadingEffect(costText(costLine))
                        .withLeadingEffect(inactiveHullItemLine(unmetHullItemRequirement))
                        .withLeadingEffect(heldBackLine(skippingShips))
                        .withLeadingEffects(logistics == null ? List.of() : logistics.lines())
                        .withLeadingEffects(aiSubsystemLines.leadingLines())
                        .withEffects(aiSubsystemLines.trailingLines()),
                () -> previewsIntegration ? IntegrationLines.preview(effectiveType, fleetMember.getHullSpec().getHullSize(), integration) : List.of(),
                expanded, tooltipWarning != null ? tooltipWarning : refusalReason);
        TextLabel affinitySection = showsAffinity(effectiveType, hidden, showChoiceHint, socketed)
                ? affinitySections.computeIfAbsent(node.getId(), id -> new TextLabel(tooltipText.body(), TOOLTIP_BODY_COLOR))
                        .refresh(signature, label -> writeBodyText(label, affinityLines(effectiveType, skillData).details()))
                : null;

        List<SkillTreeTooltipTable> tables = showChoiceHint || hidden ? List.of() : tablesFor(effectiveType, allocation.statsRevision());
        TextLabel flavour = hidden || socketed != null ? null : flavourFor(effectiveType);
        boolean expandable = expandableBodies.getOrDefault(body, false) || affinitySection != null;
        panelStyle.drawTitleBodyTooltip(title, flavour, body, bodySections.getOrDefault(body, List.of()), tables, expanded ? affinitySection : null,
                footer(expandable, expanded),
                mouseX, mouseY, alphaMult);
    }

    void renderTooltipForType(SkillNode choicePickerNode, SkillType type, NodeAllocator.Snapshot allocation, String optionRefusalReason,
                              float mouseX, float mouseY, float alphaMult) {
        if (!tooltipText.fontsLoaded()) return;

        boolean expanded = TooltipExpansion.isExpanded();
        ItemCostLine costLine = itemCostLine(choicePickerNode, type, allocation);
        String refusalReason = withoutItemCostRefusal(optionRefusalReason, costLine,
                () -> TreeAllocationSession.optionVerdict(choicePickerNode, type, allocation));
        TextLabel title = typeTooltipTitles.computeIfAbsent(type.getId(), id -> titleLabel()).refresh(type.getId(),
                label -> label.setWrapped(type.getDisplayName(), tooltipText.nodeMaxTextWidth(), TOOLTIP_MAX_TEXT_HEIGHT));
        TextLabel body = body(typeTooltipBodies, type.getId(), List.of(type.getId(), expanded, refusalReason == null ? "" : refusalReason,
                        costLine == null ? "" : costLine),
                () -> SkillNode.describeMechanics(type, fleetMember.getHullSpec().getHullSize(), false, this::listsConflictingHullMod)
                        .withDetail(moduleShareLine(type, false))
                        .withDetail(ThemeTagLine.of(type.getTags()))
                        .withDetail(modCreditLine(type))
                        .withLeadingEffect(costText(costLine)),
                List::of, expanded, refusalReason);

        panelStyle.drawTitleBodyTooltip(title, flavourFor(type), body, List.of(), tablesFor(type, allocation.statsRevision()), null,
                footer(expandableBodies.getOrDefault(body, false), expanded), mouseX, mouseY, alphaMult);
    }

    private TextLabel titleLabel() {
        return new TextLabel(tooltipText.title(), TOOLTIP_TITLE_COLOR);
    }

    private TextLabel body(Map<String, TextLabel> bodies, String key, Object signature, Supplier<NodeDescription> description,
                           Supplier<List<DescriptionLine>> integrationPreview, boolean expanded, String refusalReason) {
        TextLabel bodyLabel = bodies.computeIfAbsent(key, id -> sectionLabel());
        bodyLabel.refresh(signature, label -> {
            NodeDescription described = description.get();
            List<DescriptionLine> preview = integrationPreview.get();
            boolean sectioned = expanded && !preview.isEmpty();
            List<DescriptionLine> lines = new ArrayList<>(expanded && !sectioned ? described.all() : described.effects());
            if (refusalReason != null) {
                lines.add(new DescriptionLine(StyledText.styled(refusalReason, Style.BAD), false));
            }
            writeBodyText(label, lines);
            expandableBodies.put(label, !described.details().isEmpty() || !preview.isEmpty());
            bodySections.put(label, sectioned ? sections(key, preview, described.details()) : List.of());
        });
        return bodyLabel;
    }

    private List<TextLabel> sections(String key, List<DescriptionLine> integrationPreview, List<DescriptionLine> details) {
        TextLabel integrationSection = writeBodyText(integrationSections.computeIfAbsent(key, id -> sectionLabel()), integrationPreview);
        if (details.isEmpty()) {
            return List.of(integrationSection);
        }
        return List.of(integrationSection, writeBodyText(detailSections.computeIfAbsent(key, id -> sectionLabel()), details));
    }

    private TextLabel sectionLabel() {
        return new TextLabel(tooltipText.body(), TOOLTIP_BODY_COLOR);
    }

    private TextLabel footer(boolean expandable, boolean expanded) {
        if (!expandable) {
            return null;
        }
        return footers.computeIfAbsent(expanded, footerExpanded -> writeBodyText(new TextLabel(tooltipText.hint(), TOOLTIP_BODY_COLOR),
                List.of(plainLine(Boolean.TRUE.equals(footerExpanded) ? "ui.tooltip.collapseHint" : "ui.tooltip.expandHint"))));
    }

    private TextLabel flavourFor(SkillType type) {
        if (flavours.containsKey(type.getId())) {
            return flavours.get(type.getId());
        }
        String flavourText = flavourText(type, fleetMember);
        TextLabel flavour = flavourText == null ? null : new TextLabel(tooltipText.flavour(), Misc.getGrayColor())
                .setWrapped(flavourText, tooltipText.nodeMaxTextWidth(), TOOLTIP_MAX_TEXT_HEIGHT);
        flavours.put(type.getId(), flavour);
        return flavour;
    }

    static String flavourText(SkillType type, FleetMemberAPI fleetMember) {
        return type.getFlavourText(Misc.isAutomated(fleetMember));
    }

    private List<SkillTreeTooltipTable> tablesFor(SkillType type, int statsRevision) {
        if (statsRevision != shipTablesStatsRevision) {
            shipTablesByType.clear();
            shipTablesStatsRevision = statsRevision;
        }
        List<SkillTreeTooltipTable> cached = tablesByType.get(type.getId());
        if (cached == null) {
            cached = shipTablesByType.get(type.getId());
        }
        if (cached != null) {
            return cached;
        }
        List<TooltipTable> shipTables = shipTables(type);
        List<TooltipTable> tables = shipTables != null ? shipTables : HullModTooltipTables.forType(type, fleetMember.getHullSpec());
        List<SkillTreeTooltipTable> measured = new ArrayList<>();
        for (TooltipTable table : tables) {
            measured.add(SkillTreeTooltipTable.measure(tooltipText, table));
        }
        (shipTables != null ? shipTablesByType : tablesByType).put(type.getId(), measured);
        return measured;
    }

    private List<TooltipTable> shipTables(SkillType type) {
        if (RiftStrikeTooltipTable.appliesTo(type)) {
            return RiftStrikeTooltipTable.forType(type, fleetMember);
        }
        if (HardlightFocusTooltipTable.appliesTo(type)) {
            return HardlightFocusTooltipTable.forType(type, fleetMember);
        }
        return null;
    }

    private static String titleText(SkillType effectiveType, boolean hidden) {
        return hidden ? Translation.text("ui.node.lockedTitle") : effectiveType.getDisplayName();
    }

    private static Item grantingItem(SkillNode node, NodeAllocator.Snapshot allocation) {
        ShipSkillData skillData = allocation.skillData();
        if (node.getType().getTier().holdsItem() || !skillData.isAllocated(node.getId())) {
            return null;
        }
        String grantingSocketId = ShipTreeLinks.grantingSocket(skillData, node.getId());
        NodeGrantStatus grantStatus = grantingSocketId == null ? null : allocation.nodeGrantStatus(grantingSocketId, node.getId());
        if (grantStatus == null || grantStatus.state() != NodeGrantStatus.State.ACTIVE) {
            return null;
        }
        return ItemStore.lookup(skillData.getSocketedItem(grantingSocketId));
    }

    private static StyledText grantLine(Item grantingItem) {
        return grantingItem == null ? null : Translation.msg("subroutine.grant.grantedBy").arg("item", grantingItem.name()).styled();
    }

    void endHover() {
        hoveredCostKey = null;
    }

    private ItemCostLine itemCostLine(SkillNode node, SkillType option, NodeAllocator.Snapshot allocation) {
        ShipSkillData skillData = allocation.skillData();
        boolean allocated = skillData.isAllocated(node.getId());
        SkillItemCost charged = allocated ? ItemCostLedger.paidItemCost(skillData, node.getId()) : null;
        if (allocated && option == null) {
            return paidCostLine(charged);
        }
        SkillItemCost cost = allocation.gate().itemCost(node, option);
        if (cost == null) {
            return null;
        }
        float refund = charged != null && charged.itemId().equals(cost.itemId()) ? charged.quantity() : 0f;
        String hoverKey = node.getId() + '/' + (option == null ? "" : option.getId()) + '/' + skillData.revision();
        return unpaidCostLine(cost, heldOnHover(hoverKey, cost.itemId()) + refund);
    }

    private float heldOnHover(String hoverKey, String itemId) {
        if (!hoverKey.equals(hoveredCostKey)) {
            hoveredCostKey = hoverKey;
            hoveredItemsHeld = CostItems.heldAcross(DockedStorage.withPlayerFleetCargo(), itemId);
        }
        return hoveredItemsHeld;
    }

    static ItemCostLine paidCostLine(SkillItemCost charged) {
        return charged == null ? null : new ItemCostLine(charged, null);
    }

    static ItemCostLine unpaidCostLine(SkillItemCost cost, float available) {
        return new ItemCostLine(cost, available >= cost.quantity() ? Style.GOOD : Style.HIGHLIGHT);
    }

    static String withoutItemCostRefusal(String refusalReason, ItemCostLine costLine, Supplier<AllocationCheck.Verdict> verdict) {
        if (refusalReason == null || costLine == null) {
            return refusalReason;
        }
        NodeEligibility.Block block = verdict.get().block();
        return block != null && block.kind() == NodeEligibility.Kind.ITEM_COST ? null : refusalReason;
    }

    private AiSubsystemAccess aiSubsystemAccess(ShipSkillData skillData) {
        return AiSubsystemAccess.of(fleetMember.getVariant(), skillData);
    }

    private static StyledText costText(ItemCostLine costLine) {
        return costLine == null ? null : costLine.text();
    }

    private static StyledText modCreditLine(SkillType type) {
        ModCredit credit = SkillTree.modCredit(type.getId());
        return credit == null ? null : credit.line();
    }

    private IntegrationLines.State integrationState(ShipSkillData skillData, SkillNode node) {
        boolean offersIntegration = !planning.getAsBoolean() && AiSubsystemLines.of(node, skillData, aiSubsystemAccess(skillData)).offersIntegration();
        return IntegrationLines.State.of(skillData, node, offersIntegration, templateMark.apply(node));
    }

    private StyledText moduleShareLine(SkillType type, boolean integrated) {
        ShipHullSpecAPI hullSpec = fleetMember.getHullSpec();
        if (!ShipFacts.hasModuleSlots(hullSpec) || ModuleTrees.active()) {
            return null;
        }
        return moduleShareLine(type.moduleShareExtent(hullSpec.getHullSize(), integrated), ModuleShareSetting.percentFor(fleetMember.isStation()));
    }

    static StyledText moduleShareLine(ModuleShareExtent extent, int sharePercent) {
        if (extent == null) {
            return null;
        }
        return switch (sharePercent == 0 ? ModuleShareExtent.NONE : extent) {
            case ALL -> sharePercent >= ModuleShareSetting.MAX_PERCENT ? Translation.styled("node.moduleShare.allFull")
                    : Translation.msg("node.moduleShare.all").arg("percent", sharePercent).styled();
            case SOME -> sharePercent >= ModuleShareSetting.MAX_PERCENT ? Translation.styled("node.moduleShare.someFull")
                    : Translation.msg("node.moduleShare.some").arg("percent", sharePercent).styled();
            case NONE -> Translation.styled("node.moduleShare.none");
        };
    }

    private NodeDescription describe(SkillNode node, ShipSkillData skillData, SkillType effectiveType, boolean hidden, boolean showChoiceHint,
                                     Item socketed, List<NodeGrantStatus> socketGrantStatuses, boolean expanded) {
        boolean allocatedSocket = node.getType().getTier().holdsItem() && skillData.isAllocated(node.getId());
        if (hidden) {
            String hintKey = node.getType().getTier() == SkillTier.STABLE_LOCATION ? "ui.node.stableLocation.lockedHint" : "ui.node.lockedHint";
            return new NodeDescription(List.of(plainLine("ui.node.lockedBody"), plainLine(hintKey)), List.of());
        }
        if (socketed != null) {
            List<DescriptionLine> lines = new ArrayList<>();
            if (socketed instanceof WormholeAnchor anchor) {
                anchor.socketStatusLines(skillData, node.getId()).forEach(statusLine -> lines.add(new DescriptionLine(statusLine, false)));
            }
            if (socketed instanceof HullItem hullItem && !hullItem.hasRequirement()) {
                StyledText limitLine = hullItem.limitLine();
                if (limitLine != null) {
                    lines.add(new DescriptionLine(limitLine, false));
                }
                hullItem.kindLines().forEach(kindLine -> lines.add(new DescriptionLine(kindLine, false)));
            }
            HullSize hullSize = fleetMember.getHullSpec().getHullSize();
            List<StyledText> effectLines = socketed instanceof Subroutine subroutine ? subroutine.effectLines(expanded, hullSize, socketGrantStatuses)
                    : socketed.effectLines(expanded, hullSize);
            for (StyledText effectLine : effectLines) {
                lines.add(new DescriptionLine(effectLine, false));
            }
            if (ItemCodex.existingEntryId(socketed.definitionId()) != null) {
                lines.add(plainLine("socketable.tooltip.codexHint"));
            }
            return new NodeDescription(lines, List.of());
        }
        List<DescriptionLine> effects = new ArrayList<>();
        List<DescriptionLine> details = new ArrayList<>();
        if (showChoiceHint) {
            effects.add(plainLine("ui.node.choiceHint"));
        } else {
            IntegrationLines.State integration = integrationState(skillData, node);
            NodeDescription description = IntegrationLines.describe(effectiveType, fleetMember.getHullSpec().getHullSize(), integration,
                    this::listsConflictingHullMod);
            effects.addAll(description.effects());
            details.addAll(description.details());
            if (showsAffinity(effectiveType, false, false, null)) {
                effects.addAll(affinityLines(effectiveType, skillData).effects());
            }
            StyledText moduleShareLine = moduleShareLine(effectiveType, integration.integrated());
            if (moduleShareLine != null) {
                details.add(new DescriptionLine(moduleShareLine, false));
            }
        }
        if (allocatedSocket) {
            effects.add(plainLine(node.getType().getTier() == SkillTier.STABLE_LOCATION ? "ui.node.stableLocation.installHint" : "ui.node.socket.installHint"));
        }
        return new NodeDescription(effects, details)
                .withDetail(ThemeTagLine.of(effectiveType.getTags()))
                .withDetail(modCreditLine(effectiveType));
    }

    private boolean listsConflictingHullMod(String hullModId) {
        return KnownHullMods.knownByPlayer(hullModId) || PlayerShipFacts.hasHullMod(fleetMember.getVariant(), hullModId);
    }

    private static boolean showsAffinity(SkillType effectiveType, boolean hidden, boolean showChoiceHint, Item socketed) {
        return !hidden && !showChoiceHint && socketed == null && TypeAffinity.of(effectiveType) != null;
    }

    private NodeDescription affinityLines(SkillType effectiveType, ShipSkillData skillData) {
        List<EffectContribution> shipContributions = SkillTreeHullMod.contributions(skillData, fleetMember, fleetMember.getVariant());
        return AffinityTooltipLines.forType(effectiveType, shipContributions, fleetMember.getHullSpec().getHullSize());
    }

    private List<DescriptionLine> doctrineLines(DoctrineRewrite rewrite) {
        if (rewrite == null) {
            return List.of();
        }
        List<DescriptionLine> effects = new ArrayList<>();
        HullSize hullSize = fleetMember.getHullSpec().getHullSize();
        for (SkillTypeEffect effect : rewrite.addedEffects(hullSize)) {
            StyledText line = effect.effect().description(effect.magnitude(), hullSize);
            if (line != null) {
                effects.add(new DescriptionLine(line, effect.effect().invertsDescriptionColours()));
            }
        }
        if (rewrite.rewritten()) {
            effects.add(new DescriptionLine(Translation.msg("socketable.doctrine.originally").arg("node", rewrite.originalType().getDisplayName())
                    .styled(), false));
        }
        effects.add(new DescriptionLine(DoctrineText.rewrittenBy(rewrite), false));
        return effects;
    }

    private static StyledText heldBackLine(List<String> skippingShips) {
        return skippingShips.isEmpty() ? null : Translation.msg("ui.linkedTrees.heldBack")
                .arg("ships", String.join(Translation.text("format.list.sep"), skippingShips)).styled();
    }

    private static StyledText inactiveHullItemLine(String unmetRequirement) {
        return unmetRequirement == null ? null
                : Translation.msg("hullItem.socket.inactive").arg("requirement", HullItem.requirementText(unmetRequirement)).styled();
    }

    private static DescriptionLine plainLine(String key) {
        return new DescriptionLine(Translation.styled(key), false);
    }

    private TextLabel writeBodyText(TextLabel label, List<DescriptionLine> lines) {
        return panelStyle.writeDescription(label, lines, tooltipText.nodeMaxTextWidth(), TOOLTIP_MAX_TEXT_HEIGHT);
    }
}
