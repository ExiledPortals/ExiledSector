package exiledsector.items.hull;

import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.BasicItemTypeSupport;
import exiledsector.items.HullItem;
import exiledsector.items.HullItemType;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemTypeSupport;
import exiledsector.items.ItemVolumes;
import exiledsector.items.UnresolvedItem;
import exiledsector.items.crafting.CorruptionOdds;
import exiledsector.items.crafting.CorruptionOutcome;
import exiledsector.items.drop.SectionItemDrops;
import exiledsector.items.drop.UniqueSource;
import exiledsector.items.modifier.AffixLayout;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.modifier.SlottedLine;
import exiledsector.skills.AllocatedNode;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.SocketedItem;
import exiledsector.skills.skilleffect.DescribeContext;
import exiledsector.skills.tags.NodeRequirements;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.SplittableRandom;
import java.util.stream.Collectors;

public final class SectionItem extends HullItem {

    public static final ItemTypeSupport SUPPORT = new BasicItemTypeSupport(HullItemType.sections(), SectionItem.class, "exiledSector.HullItem",
            SectionItem::new, SectionItem::new) {
        @Override
        public String definitionsPath() {
            return SectionItem.definitionsPath();
        }

        @Override
        public ItemDefinition parseDefinition(JSONObject row) {
            return SectionItem.parseDefinition(row);
        }

        @Override
        public boolean available(SectorAPI sector) {
            return SectionItemDropSetting.sectionItemDropsOpen(sector);
        }

        @Override
        public int uniqueMinPlayerLevel() {
            return SectionItemDropSetting.unlockLevel();
        }

        @Override
        public float salvageShare() {
            return SectionItemDrops.SECTION_ITEM_SALVAGE_SHARE;
        }

        @Override
        public AffixLayout.Limits dropLimits() {
            return SectionItemDrops.DROP_LIMITS;
        }

        @Override
        public CorruptionOdds corruptionOdds(Item item) {
            ItemDefinition definition = item.definition();
            return CorruptionOdds.shared(definition != null && definition.unique() ? CorruptionOutcome.UNIQUE_SECTION_ITEM_OUTCOMES
                    : CorruptionOutcome.NANOSWARM_OUTCOMES);
        }
    };

    static final String DEFINITIONS_FILE = "hull_items.csv";
    public static final String SECTION_COLUMN = "section";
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

    SectionItem(String id, String definitionId, long seed, List<RolledModifier> explicitModifiers) {
        super(id, definitionId, seed, explicitModifiers);
    }

    public SectionItem(Item source) {
        super(source);
        copyTraitsFrom(source);
    }

    public static String definitionsPath() {
        return ExiledSector.configPath(DEFINITIONS_FILE);
    }

    static ItemDefinition parseDefinition(JSONObject row) {
        String sectionId = ModCsv.text(row, SECTION_COLUMN);
        HullItemType section = HullItemType.byIdOrNull(sectionId);
        if (section == null || !section.isSection()) {
            throw new IllegalArgumentException("section \"" + sectionId + "\" is not a ship section");
        }
        String crew = ModCsv.text(row, CREW_COLUMN);
        if (!crew.isEmpty() && !CREW_VALUES.contains(crew)) {
            throw new IllegalArgumentException("crew \"" + crew + "\" is not one of " + String.join(", ", CREW_VALUES));
        }
        return ItemDefinition.parseSectionItem(row, section, UniqueSource.parseList(row.optString(UNIQUE_SOURCE_COLUMN, "")))
                .withMechanic(row.optString(MECHANIC_COLUMN, "")).withVolume(row.optString(ItemVolumes.VOLUME_COLUMN, "")).withCrew(crew);
    }

    public HullItemType section() {
        HullItemType type = hullItemType();
        return type != null && type.isSection() ? type : null;
    }

    public String itemRequirementTag() {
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

    @Override
    public List<String> requirementTags() {
        String itemRequirementTag = itemRequirementTag();
        if (itemRequirementTag == null) {
            return super.requirementTags();
        }
        List<String> requirementTags = new ArrayList<>(super.requirementTags());
        requirementTags.add(itemRequirementTag);
        return requirementTags;
    }

    @Override
    public StyledText limitLine() {
        String itemRequirementTag = itemRequirementTag();
        return itemRequirementTag == null ? null : Translation.styled("hullItem.requirement." + itemRequirementTag);
    }

    @Override
    public String socketCategory() {
        return SocketedItem.SECTION_ITEM;
    }

    @Override
    public String socketSlotId(AllocatedNode socket) {
        HullItemType section = section();
        return section == null ? null : section.id();
    }

    @Override
    public String socketTargetSlotId() {
        HullItemType target = targetSection();
        return target == null ? null : target.id();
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

    public List<HullItemType> targetChoices() {
        HullItemType ownSection = section();
        return HullItemType.sections().stream().filter(choice -> choice != ownSection).toList();
    }

    public HullItemType targetSection() {
        List<HullItemType> choices = targetsAnotherItem() ? targetChoices() : List.of();
        if (choices.isEmpty()) {
            return null;
        }
        HullItemType target = HullItemType.byIdOrNull(targetSectionId);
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
        HullItemType current = targetSection();
        List<HullItemType> others = targetChoices().stream().filter(choice -> choice != current).toList();
        targetSectionId = others.get(random.nextInt(others.size())).id();
        return true;
    }

    @Override
    public void copyTraitsFrom(Item source) {
        if (source instanceof SectionItem sectionItem) {
            targetSectionId = sectionItem.targetSectionId;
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
        HullItemType target = targetSection();
        if (target == null) {
            return super.implicitSlottedLines(withRollRanges, describeContext);
        }
        List<SlottedLine> lines = new ArrayList<>();
        lines.add(new SlottedLine(Translation.msg("hullItem.target.line").arg("section", target.displayName()).styled()));
        if (withRollRanges) {
            String choices = targetChoices().stream().map(HullItemType::displayName).collect(Collectors.joining(", "));
            lines.add(new SlottedLine(Translation.msg("hullItem.target.choices").arg("sections", choices).styled()));
        }
        lines.addAll(super.implicitSlottedLines(withRollRanges, describeContext));
        return lines;
    }
}
