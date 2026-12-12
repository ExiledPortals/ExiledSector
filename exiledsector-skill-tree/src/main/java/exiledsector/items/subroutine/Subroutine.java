package exiledsector.items.subroutine;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.i18n.Style;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.BasicItemTypeSupport;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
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
import exiledsector.items.modifier.SlottedLine;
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
import exiledsector.skills.tags.ThemeTagLine;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.SplittableRandom;

public final class Subroutine extends Item implements NodeSocketable {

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
        lines.addAll(kindLines());
        return lines;
    }

    @Override
    protected List<SlottedLine> kindEffectLines(boolean withRollRanges, HullSize hullSize) {
        return kindEffectLines(NodeGrantStatus.lastKnown(id()), withRollRanges, hullSize);
    }

    public List<StyledText> effectLines(boolean withRollRanges, HullSize hullSize, List<NodeGrantStatus> grantStatuses) {
        return effectLinesLedBy(kindEffectLines(grantStatuses, withRollRanges, hullSize), withRollRanges, hullSize);
    }

    private List<SlottedLine> kindEffectLines(List<NodeGrantStatus> grantStatuses, boolean withRollRanges, HullSize hullSize) {
        SubroutineKind kind = subroutineKind();
        List<SlottedLine> lines = new ArrayList<>();
        if (kind == SubroutineKind.ROOT_CONDUIT) {
            addKindEffect(lines, Translation.msg("socketable.rootConduit.line").arg("value", Math.round(RootConduits.AFFINITY_PER_NODE))
                    .arg("affinity", Translation.text("affinity." + conduitAffinity().name() + ".name")).styled(), withRollRanges);
        } else if (kind == SubroutineKind.MODSPEC_CACHE) {
            for (String nodeId : currentNodeIds()) {
                NodeGrantStatus status = NodeGrantStatus.find(grantStatuses, nodeId);
                addAllocationLines(lines, nodeId, status != null ? status : idleStatus(nodeId), withRollRanges, hullSize);
            }
        } else if (kind == SubroutineKind.DOCTRINE) {
            DoctrineArchive archive = DoctrineArchives.get(definitionId());
            if (archive != null) {
                addKindEffect(lines, DoctrineText.revisionLine(definitionId(), firmwareRevision()), withRollRanges);
                DoctrineText.effectLines(archive).forEach(effectLine -> addKindEffect(lines, effectLine, withRollRanges));
            }
        } else if (RadiusUniques.copiesNotables(definition())) {
            addKindEffect(lines, DoctrineText.revisionLine(definitionId(), firmwareRevision()), withRollRanges);
        }
        return lines;
    }

    private void addKindEffect(List<SlottedLine> lines, StyledText effectLine, boolean withRollRanges) {
        SlottedLine caption = withRollRanges ? kindEffectCaption(null) : null;
        if (caption != null) {
            lines.add(caption);
        }
        lines.add(new SlottedLine(effectLine));
    }

    private static List<StyledText> nodeEffectLines(SkillNode node, HullSize hullSize) {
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

    private void addAllocationLines(List<SlottedLine> lines, String nodeId, NodeGrantStatus status, boolean withRollRanges, HullSize hullSize) {
        SkillNode node = SkillTree.getDeclared(nodeId);
        if (node == null) {
            addKindEffect(lines, Translation.styled("subroutine.grant.unknownNode"), withRollRanges);
            return;
        }
        SlottedLine caption = withRollRanges ? kindEffectCaption(ThemeTagLine.of(node.getType().getTags())) : null;
        if (caption != null) {
            lines.add(caption);
        }
        NodeGrantStatus.State state = status == null ? NodeGrantStatus.State.ACTIVE : status.state();
        String key = switch (state) {
            case ACTIVE, READY -> "subroutine.grant.allocates";
            case BY_PATH -> "subroutine.grant.byPath";
            case DUPLICATE -> "subroutine.grant.duplicate";
            case INELIGIBLE -> "subroutine.grant.ineligible";
            case VOLUME_OFF -> "subroutine.grant.volumeOff";
            case UNKNOWN_NODE -> "subroutine.grant.unknownNode";
        };
        StyledText allocationLine = Translation.msg(key).arg("node", node.getDisplayName()).styled();
        lines.add(new SlottedLine(allocationLine, node.getDisplayName(), nodeEffectLines(node, hullSize)));
        if (state == NodeGrantStatus.State.INELIGIBLE && status.reason() != null && !status.reason().isEmpty()) {
            lines.add(new SlottedLine(StyledText.styled(status.reason(), Style.BAD)));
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
        if (subroutineKind() == SubroutineKind.UNIQUE) {
            RadiusSize radiusSize = UniqueSubroutineRadii.sizeOf(definitionId());
            return radiusSize == null ? List.of() : List.of(SubroutineRadius.radiusLine(radiusSize));
        }
        if (subroutineKind() != SubroutineKind.DOCTRINE) {
            return List.of();
        }
        DoctrineArchive archive = DoctrineArchives.get(definitionId());
        return List.of(archive == null ? Translation.styled("socketable.doctrine.inert") : SubroutineRadius.radiusLine(archive.radiusSize()));
    }

    @Override
    public StyledText limitLine() {
        return subroutineKind() == SubroutineKind.DOCTRINE || RadiusUniques.copiesNotables(definition()) ? DoctrineText.limitLine() : null;
    }
}
