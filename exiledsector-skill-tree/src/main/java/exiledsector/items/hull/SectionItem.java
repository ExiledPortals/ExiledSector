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
import exiledsector.items.crafting.CorruptionOdds;
import exiledsector.items.crafting.CorruptionOutcome;
import exiledsector.items.drop.HullItemDropSetting;
import exiledsector.items.drop.SectionItemDrops;
import exiledsector.items.drop.UniqueSource;
import exiledsector.items.modifier.AffixLayout;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.skills.tags.NodeRequirements;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class SectionItem extends HullItem {

    public static final List<CorruptionOutcome> UNIQUE_CORRUPTION_OUTCOMES = List.of(CorruptionOutcome.NOTHING, CorruptionOutcome.IMPLICIT_REPLACED,
            CorruptionOutcome.VALUES_RANDOMISED, CorruptionOutcome.MODIFIERS_RANDOMISED, CorruptionOutcome.BECAME_RARE);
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
            return HullItemDropSetting.hullItemDropsOpen(sector);
        }

        @Override
        public int uniqueMinPlayerLevel() {
            return HullItemDropSetting.unlockLevel();
        }

        @Override
        public float salvageShare() {
            return SectionItemDrops.SECTION_ITEM_SALVAGE_SHARE;
        }

        @Override
        public AffixLayout.Limits dropLimits(ItemDefinition definition) {
            return SectionItemDrops.DROP_LIMITS;
        }

        @Override
        public CorruptionOdds corruptionOdds(Item item) {
            ItemDefinition definition = item.definition();
            return CorruptionOdds.shared(definition != null && definition.unique() ? UNIQUE_CORRUPTION_OUTCOMES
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

    private transient List<List<RolledModifier>> effectCheckedModifiers;
    private transient String cachedEffectRequirementTag;

    SectionItem(String id, String definitionId, long seed, List<RolledModifier> explicitModifiers) {
        super(id, definitionId, seed, explicitModifiers);
    }

    public SectionItem(Item source) {
        super(source);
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

    public String itemRequirementTag() {
        ItemDefinition definition = definition();
        String crew = definition == null ? null : definition.crew();
        if (CREWED.equals(crew)) {
            return NodeRequirements.CREWED;
        }
        if (AUTOMATED.equals(crew)) {
            return NodeRequirements.AUTOMATED;
        }
        refreshEffectRequirementTag();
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

    private void refreshEffectRequirementTag() {
        List<List<RolledModifier>> modifiers = List.of(explicits(), implicits());
        if (modifiers.equals(effectCheckedModifiers)) {
            return;
        }
        effectCheckedModifiers = List.of(List.copyOf(modifiers.get(0)), List.copyOf(modifiers.get(1)));
        cachedEffectRequirementTag = skillEffects().stream().map(effect -> effect.effect().requirementTag()).filter(Objects::nonNull).findFirst().orElse(null);
    }
}
