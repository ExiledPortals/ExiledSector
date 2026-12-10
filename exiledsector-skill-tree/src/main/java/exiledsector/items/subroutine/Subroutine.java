package exiledsector.items.subroutine;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import exiledsector.i18n.Style;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.BasicItemTypeSupport;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemTooltip;
import exiledsector.items.ItemType;
import exiledsector.items.ItemTypeSupport;
import exiledsector.items.NodeSocketable;
import exiledsector.items.UnresolvedItem;
import exiledsector.items.crafting.CorruptionOdds;
import exiledsector.items.crafting.CorruptionOutcome;
import exiledsector.items.drop.NpcItems;
import exiledsector.items.modifier.CorruptionTier;
import exiledsector.items.modifier.ItemRoller;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.subroutine.doctrine.DoctrineArchive;
import exiledsector.items.subroutine.doctrine.DoctrineArchives;
import exiledsector.items.subroutine.doctrine.DoctrineRewriter;
import exiledsector.items.subroutine.doctrine.DoctrineText;
import exiledsector.items.subroutine.doctrine.FrozenDoctrineNodes;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierLine;
import exiledsector.skills.AffinitySteps;
import exiledsector.skills.DescriptionLine;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.NodeReplacements;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.radius.RadiusSize;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.SplittableRandom;

public final class Subroutine extends Item implements NodeSocketable {

    public record AllocatedNodeEffects(String nodeName, List<StyledText> effectLines) {
    }

    public static final ItemTypeSupport SUPPORT = new BasicItemTypeSupport(ItemType.SUBROUTINE, Subroutine.class, "exiledSector.Subroutine",
            Subroutine::new, Subroutine::new) {
        @Override
        public String definitionsPath() {
            return SubroutineDefinitions.dataPath();
        }

        @Override
        public ItemDefinition parseDefinition(JSONObject row) {
            return SubroutineDefinitions.parse(row);
        }

        @Override
        public int uniqueMinPlayerLevel() {
            return UniqueSubroutinesSetting.unlockLevel();
        }

        @Override
        public boolean ownsItemId(String itemId) {
            return NpcItems.isNpcId(itemId);
        }

        @Override
        public Item resolveItem(String itemId) {
            return NpcItems.resolve(itemId);
        }

        @Override
        public boolean inGenericPools(ItemDefinition definition) {
            return SkillTreeSetting.enabled() && SubroutineKind.inGenericPools(definition);
        }

        @Override
        public List<ItemData> rollSalvage(Random random, float chance) {
            return SkillTreeSetting.enabled() ? ModspecCaches.rollSalvage(random, chance) : List.of();
        }

        @Override
        public boolean uniqueRarity(ItemDefinition definition) {
            SubroutineKind kind = SubroutineKind.of(definition);
            return kind != null && kind.uniqueRarity();
        }

        @Override
        public boolean lockedFromCraftingItem(ItemDefinition definition) {
            return SubroutineKind.isUnique(definition);
        }

        @Override
        public CorruptionOdds corruptionOdds(Item item) {
            ModspecCaches.CacheBase cache = cacheBaseOf(item);
            CorruptionOdds odds = CorruptionOdds.shared(CorruptionOutcome.SUBROUTINE_OUTCOMES);
            return cache == null ? odds : odds.withFixedChance(CorruptionOutcome.NODE_ADDED, cache.corruptNodeChance());
        }

        @Override
        public CorruptionOdds twiceCorruptionOdds(Item item) {
            ModspecCaches.CacheBase cache = cacheBaseOf(item);
            CorruptionOdds odds = CorruptionOdds.shared(CorruptionOutcome.TWICE_CORRUPTION_OUTCOMES);
            return cache == null ? odds : odds.withFixedChance(CorruptionOutcome.NODE_ADDED, cache.twiceCorruptNodeChance());
        }

        @Override
        public Item corrupt(CorruptionOutcome outcome, Item item, Random random) {
            return outcome == CorruptionOutcome.NODE_ADDED && item instanceof Subroutine subroutine && subroutine.addRolledNode(random) ? item : null;
        }
    };

    private static ModspecCaches.CacheBase cacheBaseOf(Item item) {
        return SubroutineKind.MODSPEC_CACHE.matches(item) ? ModspecCaches.base(item.definitionId()) : null;
    }

    private List<String> rolledNodeIds;
    private FrozenDoctrineNodes frozenDoctrineNodes;

    Subroutine(String id, String definitionId, long seed, List<RolledModifier> explicitModifiers) {
        super(id, definitionId, seed, explicitModifiers);
        settleCreationRolls();
    }

    public Subroutine(Item source) {
        super(source);
        List<String> sourceNodeIds = null;
        FrozenDoctrineNodes sourceFrozen = null;
        if (source instanceof Subroutine subroutine) {
            sourceNodeIds = subroutine.rolledNodeIds;
            sourceFrozen = subroutine.frozenDoctrineNodes;
        } else if (source instanceof UnresolvedItem unresolved) {
            sourceNodeIds = unresolved.rolledNodeIds();
            sourceFrozen = unresolved.frozenDoctrineNodes();
        }
        rolledNodeIds = sourceNodeIds == null || sourceNodeIds.isEmpty() ? null : new ArrayList<>(sourceNodeIds);
        frozenDoctrineNodes = sourceFrozen == null ? null : sourceFrozen.copy();
        settleCreationRolls();
    }

    @Override
    protected Object readResolve() {
        Object resolved = super.readResolve();
        if (resolved == this) {
            settleCreationRolls();
        }
        return resolved;
    }

    private void settleCreationRolls() {
        SubroutineKind kind = subroutineKind();
        if (kind == null) {
            return;
        }
        boolean infested = DoctrineArchives.infested(definitionId());
        if ((kind.bornCorrupted() || EmptyShells.emptyShells(definition())) && !infested && corruption() == null) {
            corrupt(CorruptionOutcome.INNATE);
        }
        if (infested && corruption() == CorruptionOutcome.INNATE) {
            corrupt(null);
        }
        if (kind.rollsNode() && rolledNodeIds == null) {
            List<String> rolled = SubroutineNodePools.roll(definition(), seed());
            rolledNodeIds = rolled.isEmpty() ? null : new ArrayList<>(rolled);
        }
    }

    @Override
    public void copyTraitsFrom(Item source) {
        if (!(source instanceof Subroutine subroutine) || !subroutine.definitionId().equals(definitionId())) {
            return;
        }
        if (subroutine.rolledNodeIds != null) {
            rolledNodeIds = new ArrayList<>(subroutine.rolledNodeIds);
        }
        if (subroutine.frozenDoctrineNodes != null && subroutine.seed() == seed()) {
            frozenDoctrineNodes = subroutine.frozenDoctrineNodes.copy();
        }
    }

    @Override
    public void keepWhenUnresolved(UnresolvedItem unresolved) {
        unresolved.keepRolledNodeIds(rolledNodeIds());
        unresolved.keepFrozenDoctrineNodes(frozenDoctrineNodes == null ? null : frozenDoctrineNodes.copy());
    }

    @Override
    public void writeTooltipSections(TooltipMakerAPI tooltip, HullSize hullSize, boolean showRollRanges) {
        if (showRollRanges) {
            for (AllocatedNodeEffects allocated : allocatedNodeEffects(hullSize)) {
                ItemTooltip.addSection(tooltip, allocated.nodeName(), allocated.effectLines());
            }
        }
    }

    @Override
    public ItemType type() {
        return ItemType.SUBROUTINE;
    }

    @Override
    public Modifier implicitModifier(String modifierId) {
        Modifier corruptionImplicit = SubroutineImplicits.byId(modifierId);
        return corruptionImplicit != null ? corruptionImplicit : super.implicitModifier(modifierId);
    }

    @Override
    public ModifierLine implicitLine(String effectName) {
        return SubroutineImplicits.line(effectName);
    }

    @Override
    public List<Modifier> implicitCorruptionPool() {
        return SubroutineImplicits.corruptionPool();
    }

    @Override
    public CorruptionTier implicitCorruptionTier(String modifierId) {
        return SubroutineImplicits.tierOf(modifierId);
    }

    public SubroutineKind subroutineKind() {
        ItemDefinition definition = definition();
        return SubroutineKind.of(definition);
    }

    public List<String> rolledNodeIds() {
        return rolledNodeIds == null ? List.of() : List.copyOf(rolledNodeIds);
    }

    boolean addRolledNode(Random random) {
        if (subroutineKind() == null || !subroutineKind().rollsNode()) {
            return false;
        }
        List<String> held = currentNodeIds();
        List<String> candidates = SubroutineNodePools.candidates(definition()).stream()
                .filter(nodeId -> !held.contains(NodeReplacements.current(nodeId))).toList();
        if (candidates.isEmpty()) {
            return false;
        }
        List<String> nodeIds = new ArrayList<>(rolledNodeIds());
        nodeIds.add(candidates.get(random.nextInt(candidates.size())));
        rolledNodeIds = nodeIds;
        return true;
    }

    public List<String> currentNodeIds() {
        if (rolledNodeIds == null) {
            return List.of();
        }
        List<String> currentIds = new ArrayList<>(rolledNodeIds.size());
        for (String rolledNodeId : rolledNodeIds) {
            String currentId = NodeReplacements.current(rolledNodeId);
            if (!currentIds.contains(currentId)) {
                currentIds.add(currentId);
            }
        }
        return currentIds;
    }

    @Override
    public boolean canSocketInto(SkillNode socket) {
        return socket != null && socket.getType().getTier() == SkillTier.SOCKET && subroutineKind() != null;
    }

    @Override
    public List<StyledText> detailLines() {
        List<StyledText> lines = new ArrayList<>(super.detailLines());
        lines.addAll(allocationLines(NodeGrantStatus.lastKnown(id())));
        lines.addAll(kindLines());
        return lines;
    }

    public List<StyledText> allocationLines(List<NodeGrantStatus> statuses) {
        return allocationLines(statuses, false, null);
    }

    public List<StyledText> allocationLines(List<NodeGrantStatus> statuses, boolean withNodeEffects, HullSize hullSize) {
        if (subroutineKind() != SubroutineKind.MODSPEC_CACHE) {
            return List.of();
        }
        List<StyledText> lines = new ArrayList<>();
        for (String nodeId : currentNodeIds()) {
            NodeGrantStatus status = NodeGrantStatus.find(statuses, nodeId);
            addAllocationLines(lines, nodeId, status != null ? status : idleStatus(nodeId));
            if (withNodeEffects) {
                for (StyledText effectLine : nodeEffectLines(nodeId, hullSize)) {
                    lines.add(Translation.msg("subroutine.grant.effectLine").arg("line", effectLine).styled());
                }
            }
        }
        return lines;
    }

    public List<AllocatedNodeEffects> allocatedNodeEffects(HullSize hullSize) {
        if (subroutineKind() != SubroutineKind.MODSPEC_CACHE) {
            return List.of();
        }
        List<AllocatedNodeEffects> allocated = new ArrayList<>();
        for (String nodeId : currentNodeIds()) {
            SkillNode node = SkillTree.getDeclared(nodeId);
            List<StyledText> effectLines = nodeEffectLines(nodeId, hullSize);
            if (node != null && !effectLines.isEmpty()) {
                allocated.add(new AllocatedNodeEffects(node.getDisplayName(), effectLines));
            }
        }
        return allocated;
    }

    private static List<StyledText> nodeEffectLines(String nodeId, HullSize hullSize) {
        SkillNode node = SkillTree.getDeclared(nodeId);
        if (node == null) {
            return List.of();
        }
        List<StyledText> effectLines = new ArrayList<>();
        for (DescriptionLine effectLine : SkillNode.describeEffects(node.getType(), hullSize)) {
            effectLines.add(effectLine.display());
        }
        return effectLines;
    }

    private static NodeGrantStatus idleStatus(String nodeId) {
        if (SkillTree.getDeclared(nodeId) == null) {
            return NodeGrantStatus.of(nodeId, NodeGrantStatus.State.UNKNOWN_NODE);
        }
        return SkillTree.get(nodeId) == null ? NodeGrantStatus.of(nodeId, NodeGrantStatus.State.VOLUME_OFF) : null;
    }

    private static void addAllocationLines(List<StyledText> lines, String nodeId, NodeGrantStatus status) {
        SkillNode node = SkillTree.getDeclared(nodeId);
        String nodeName = node == null ? "" : node.getDisplayName();
        NodeGrantStatus.State state = status == null ? NodeGrantStatus.State.ACTIVE : status.state();
        switch (state) {
            case ACTIVE, READY -> lines.add(Translation.msg("subroutine.grant.allocates").arg("node", nodeName).styled());
            case BY_PATH -> lines.add(Translation.msg("subroutine.grant.byPath").arg("node", nodeName).styled());
            case DUPLICATE -> lines.add(Translation.msg("subroutine.grant.duplicate").arg("node", nodeName).styled());
            case INELIGIBLE -> {
                lines.add(Translation.msg("subroutine.grant.ineligible").arg("node", nodeName).styled());
                if (status.reason() != null && !status.reason().isEmpty()) {
                    lines.add(StyledText.styled(status.reason(), Style.BAD));
                }
            }
            case VOLUME_OFF -> lines.add(Translation.msg("subroutine.grant.volumeOff").arg("node", nodeName).styled());
            case UNKNOWN_NODE -> lines.add(Translation.styled("subroutine.grant.unknownNode"));
        }
    }

    public FrozenDoctrineNodes frozenDoctrineNodes() {
        return frozenDoctrineNodes == null ? new FrozenDoctrineNodes() : frozenDoctrineNodes;
    }

    public FrozenDoctrineNodes writableFrozenDoctrineNodes() {
        if (frozenDoctrineNodes == null) {
            frozenDoctrineNodes = new FrozenDoctrineNodes();
        }
        return frozenDoctrineNodes;
    }

    public int firmwareRevision() {
        return DoctrineRewriter.revision(seed());
    }

    @Override
    public boolean hasTunableTrait() {
        return subroutineKind() == SubroutineKind.DOCTRINE || RadiusUniques.copiesNotables(definition()) || tuningSwapsKeptModifier();
    }

    @Override
    public boolean tuningSwapsKeptModifier() {
        ItemDefinition definition = definition();
        return definition != null && definition.keepsOneModifier() && definition.pool().size() > 1;
    }

    @Override
    public boolean tuneTrait(Random random) {
        if (tuningSwapsKeptModifier()) {
            replaceExplicits(ItemRoller.rerollKeptModifier(definition(), explicits(), random));
            return true;
        }
        if (!hasTunableTrait()) {
            return false;
        }
        int revisionBefore = firmwareRevision();
        do {
            reseed(random.nextLong());
        } while (firmwareRevision() == revisionBefore);
        frozenDoctrineNodes = null;
        return true;
    }

    public SkillEffect conduitAffinity() {
        List<SkillEffect> affinities = AffinitySteps.affinities();
        return affinities.get(new SplittableRandom(seed()).nextInt(affinities.size()));
    }

    @Override
    public List<StyledText> kindLines() {
        if (subroutineKind() == SubroutineKind.ROOT_CONDUIT) {
            return List.of(Translation.msg("socketable.rootConduit.line").arg("value", Math.round(RootConduits.AFFINITY_PER_NODE))
                    .arg("affinity", Translation.text("affinity." + conduitAffinity().name() + ".name")).styled());
        }
        if (subroutineKind() == SubroutineKind.UNIQUE) {
            RadiusSize radiusSize = UniqueSubroutineRadii.sizeOf(definitionId());
            List<StyledText> lines = new ArrayList<>();
            if (RadiusUniques.copiesNotables(definition())) {
                lines.add(DoctrineText.revisionLine(definitionId(), firmwareRevision()));
            }
            if (radiusSize != null) {
                lines.add(SubroutineRadius.radiusLine(radiusSize));
            }
            return lines;
        }
        if (subroutineKind() != SubroutineKind.DOCTRINE) {
            return List.of();
        }
        List<StyledText> lines = new ArrayList<>();
        lines.add(DoctrineText.revisionLine(definitionId(), firmwareRevision()));
        DoctrineArchive archive = DoctrineArchives.get(definitionId());
        if (archive == null) {
            lines.add(Translation.styled("socketable.doctrine.inert"));
            return lines;
        }
        lines.add(SubroutineRadius.radiusLine(archive.radiusSize()));
        return lines;
    }

    @Override
    public StyledText limitLine() {
        return subroutineKind() == SubroutineKind.DOCTRINE || RadiusUniques.copiesNotables(definition()) ? DoctrineText.limitLine() : null;
    }
}
