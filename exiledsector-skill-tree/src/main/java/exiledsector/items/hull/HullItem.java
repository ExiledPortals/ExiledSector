package exiledsector.items.hull;

import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.i18n.StyledText;
import exiledsector.items.modifier.SlottedLine;
import exiledsector.i18n.Translation;
import exiledsector.items.BasicItemTypeSupport;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemKind;
import exiledsector.items.NodeSocketable;
import exiledsector.items.ItemType;
import exiledsector.items.ItemTypeSupport;
import exiledsector.items.ItemVolumes;
import exiledsector.items.UnresolvedItem;
import exiledsector.items.crafting.CorruptionOdds;
import exiledsector.items.crafting.CorruptionOutcome;
import exiledsector.items.drop.HullItemDrops;
import exiledsector.items.drop.UniqueSource;
import exiledsector.items.modifier.AffixLayout;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.DescribeContext;
import exiledsector.skills.tags.NodeRequirements;
import exiledsector.skills.tags.ShipProfile;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.SplittableRandom;
import java.util.stream.Collectors;

public final class HullItem extends Item implements NodeSocketable {

    public static final ItemTypeSupport SUPPORT = new BasicItemTypeSupport(ItemType.HULL_ITEM, HullItem.class, "exiledSector.HullItem",
            HullItem::new, HullItem::new) {
        @Override
        public String definitionsPath() {
            return HullItem.definitionsPath();
        }

        @Override
        public ItemDefinition parseDefinition(JSONObject row) {
            return HullItem.parseDefinition(row);
        }

        @Override
        public boolean available(SectorAPI sector) {
            return HullUpgradesSetting.hullItemDropsOpen(sector);
        }

        @Override
        public int uniqueMinPlayerLevel() {
            return HullUpgradesSetting.unlockLevel();
        }

        @Override
        public float salvageShare() {
            return HullItemDrops.HULL_ITEM_SALVAGE_SHARE;
        }

        @Override
        public AffixLayout.Limits dropLimits() {
            return HullItemDrops.DROP_LIMITS;
        }

        @Override
        public CorruptionOdds corruptionOdds(Item item) {
            ItemDefinition definition = item.definition();
            return CorruptionOdds.shared(definition != null && definition.unique() ? CorruptionOutcome.UNIQUE_HULL_ITEM_OUTCOMES
                    : CorruptionOutcome.NANOSWARM_OUTCOMES);
        }
    };

    static final String DEFINITIONS_FILE = "hull_items.csv";
    public static final String UNIQUE_SOURCE_COLUMN = "source";
    static final String MECHANIC_COLUMN = "mechanic";
    public static final List<String> MECHANICS = List.of(ItemDefinition.ONE_OF_MECHANIC);
    static final String CREW_COLUMN = "crew";
    public static final String CREWED = "crewed";
    public static final String AUTOMATED = "automated";
    public static final List<String> CREW_VALUES = List.of(CREWED, AUTOMATED);

    private String targetSectionId;
    private transient List<List<RolledModifier>> effectCheckedModifiers;
    private transient boolean cachedTargetsAnotherItem;
    private transient String cachedEffectRequirementTag;

    HullItem(String id, String definitionId, long seed, List<RolledModifier> explicitModifiers) {
        super(id, definitionId, seed, explicitModifiers);
    }

    public HullItem(Item source) {
        super(source);
        copyTraitsFrom(source);
    }

    public static String definitionsPath() {
        return ExiledSector.configPath(DEFINITIONS_FILE);
    }

    static ItemDefinition parseDefinition(JSONObject row) {
        String sectionId = ModCsv.text(row, "section");
        ItemKind kind = ItemKind.byIdOrNull(sectionId);
        if (kind == null || kind.type() != ItemType.HULL_ITEM) {
            throw new IllegalArgumentException("section \"" + sectionId + "\" is not a ship section");
        }
        String crew = ModCsv.text(row, CREW_COLUMN);
        if (!crew.isEmpty() && !CREW_VALUES.contains(crew)) {
            throw new IllegalArgumentException("crew \"" + crew + "\" is not one of " + String.join(", ", CREW_VALUES));
        }
        return ItemDefinition.parse(row, kind, UniqueSource.parseList(row.optString(UNIQUE_SOURCE_COLUMN, "")))
                .withMechanic(row.optString(MECHANIC_COLUMN, "")).withVolume(row.optString(ItemVolumes.VOLUME_COLUMN, "")).withCrew(crew);
    }

    @Override
    public ItemType type() {
        return ItemType.HULL_ITEM;
    }

    public ShipSection section() {
        return ShipSection.of(kind());
    }

    @Override
    public boolean canSocketInto(SkillNode socket) {
        return socket != null && socket.getType().getTier() == SkillTier.SOCKET && section() != null;
    }

    public String requirementTag() {
        ItemDefinition definition = definition();
        String crew = definition == null ? null : definition.crew();
        if (CREWED.equals(crew)) {
            return NodeRequirements.CREWED;
        }
        if (AUTOMATED.equals(crew)) {
            return NodeRequirements.AUTOMATED;
        }
        refreshEffectFacts();
        return cachedEffectRequirementTag;
    }

    public boolean hasRequirement() {
        ShipSection section = section();
        return (section != null && section.requirementTag() != null) || requirementTag() != null;
    }

    public String unmetRequirement(ShipProfile fit) {
        if (fit == null) {
            return null;
        }
        List<String> requirementTags = new ArrayList<>(2);
        ShipSection section = section();
        if (section != null && section.requirementTag() != null) {
            requirementTags.add(section.requirementTag());
        }
        String itemRequirementTag = requirementTag();
        if (itemRequirementTag != null) {
            requirementTags.add(itemRequirementTag);
        }
        return requirementTags.isEmpty() ? null : NodeRequirements.firstUnmet(requirementTags, fit);
    }

    public static String requirementText(String requirementTag) {
        return Translation.text("framework.requirement." + requirementTag);
    }

    @Override
    public StyledText limitLine() {
        String requirementTag = requirementTag();
        return requirementTag == null ? null : Translation.styled("hullItem.requirement." + requirementTag);
    }

    public boolean targetsAnotherItem() {
        refreshEffectFacts();
        return cachedTargetsAnotherItem;
    }

    private void refreshEffectFacts() {
        List<List<RolledModifier>> modifiers = List.of(explicits(), implicits());
        if (modifiers.equals(effectCheckedModifiers)) {
            return;
        }
        effectCheckedModifiers = List.of(List.copyOf(modifiers.get(0)), List.copyOf(modifiers.get(1)));
        List<SkillTypeEffect> effects = skillEffects();
        cachedTargetsAnotherItem = effects.stream().anyMatch(effect -> effect.effect().targetsSocketedItem());
        cachedEffectRequirementTag = effects.stream().map(effect -> effect.effect().requirementTag()).filter(Objects::nonNull).findFirst().orElse(null);
    }

    public List<ShipSection> targetChoices() {
        ShipSection ownSection = section();
        return ShipSection.all().stream().filter(choice -> choice != ownSection).toList();
    }

    public ShipSection targetSection() {
        List<ShipSection> choices = targetsAnotherItem() ? targetChoices() : List.of();
        if (choices.isEmpty()) {
            return null;
        }
        ShipSection target = ShipSection.byIdOrNull(targetSectionId);
        if (target == null || !choices.contains(target)) {
            target = choices.get(new SplittableRandom(seed()).nextInt(choices.size()));
            targetSectionId = target.id();
        }
        return target;
    }

    @Override
    public boolean hasTunableTrait() {
        return targetsAnotherItem() && targetChoices().size() > 1;
    }

    @Override
    public boolean tuneTrait(Random random) {
        if (!hasTunableTrait()) {
            return false;
        }
        ShipSection current = targetSection();
        List<ShipSection> others = targetChoices().stream().filter(choice -> choice != current).toList();
        targetSectionId = others.get(random.nextInt(others.size())).id();
        return true;
    }

    @Override
    public void copyTraitsFrom(Item source) {
        if (source instanceof HullItem hullItem) {
            targetSectionId = hullItem.targetSectionId;
        } else if (source instanceof UnresolvedItem unresolved && unresolved.targetId() != null) {
            targetSectionId = unresolved.targetId();
        }
    }

    @Override
    public void keepWhenUnresolved(UnresolvedItem unresolved) {
        unresolved.keepTarget(targetSectionId);
    }

    @Override
    protected List<SlottedLine> implicitSlottedLines(boolean withRollRanges, DescribeContext describeContext) {
        ShipSection target = targetSection();
        if (target == null) {
            return super.implicitSlottedLines(withRollRanges, describeContext);
        }
        List<SlottedLine> lines = new ArrayList<>();
        lines.add(new SlottedLine(Translation.msg("hullItem.target.line").arg("section", target.displayName()).styled()));
        if (withRollRanges) {
            String choices = targetChoices().stream().map(ShipSection::displayName).collect(Collectors.joining(", "));
            lines.add(new SlottedLine(Translation.msg("hullItem.target.choices").arg("sections", choices).styled()));
        }
        lines.addAll(super.implicitSlottedLines(withRollRanges, describeContext));
        return lines;
    }
}
