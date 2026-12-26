package exiledsector.items.lpc;

import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.data.CsvTable;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.CorruptionImplicitPool;
import exiledsector.items.modifier.ModifierScope;
import exiledsector.items.unlocked.UnlockedCatalogue;
import exiledsector.items.unlocked.UnlockedDataRules;
import exiledsector.items.unlocked.UnlockedDefinitions;
import exiledsector.items.unlocked.UnlockedItemSupport;
import exiledsector.items.unlocked.UnlockedModifierCodex;
import exiledsector.items.unlocked.UnlockedModifierEffects;
import exiledsector.items.unlocked.UnlockedModifierPool;
import exiledsector.loot.DropType;
import exiledsector.loot.FleetFittings;
import exiledsector.ui.codex.CodexModifierPage;
import org.apache.log4j.Logger;

import java.util.List;
import java.util.Set;

public final class UnlockedLpcs {

    public static final String MODIFIERS_PATH = ExiledSector.configPath("lpc_modifiers.csv");
    public static final String UNIQUES_PATH = ExiledSector.configPath("unique_lpcs.csv");
    public static final String IMPLICITS_PATH = ExiledSector.configPath("unlocked_lpc_corruption_implicits.csv");
    public static final String EXCLUSIONS_PATH = ExiledSector.configPath("unlocked_lpc_exclusions.csv");
    public static final String EXCLUSIONS_COLUMN = "wing";
    public static final String COMMON_ID = "unlocked_lpc_common";
    public static final String RARE_ID = "unlocked_lpc_rare";
    public static final String RATE_ID = "unlocked_lpc";
    public static final String SAVE_ALIAS = "exiledSector.UnlockedLpc";
    static final String CONDITION_KEY_PREFIX = "unlockedLpc.condition.";
    static final List<String> NEVER_WRAPPED_TAGS = List.of(Tags.WING_NO_DROP, Tags.WING_NO_SELL, Tags.SWARM_FIGHTER);

    public static final CsvTable<Set<String>> EXCLUSIONS = CsvTable.idSet(EXCLUSIONS_PATH, EXCLUSIONS_COLUMN, Logger.getLogger(UnlockedLpcs.class));
    public static final UnlockedModifierEffects EFFECTS = new UnlockedModifierEffects(ItemType.LPC, List.of(UnlockedLpcModifier.values()));
    public static final UnlockedModifierPool<FighterWingSpecAPI> POOL = new UnlockedModifierPool<>(new UnlockedModifierPool.Shape<>(ModifierScope.LPC,
            MODIFIERS_PATH, List.of(WingCondition.values()), "wing", COMMON_ID, RARE_ID, UnlockedLpcSpecs::baseSpec));
    public static final UnlockedDefinitions DEFINITIONS = new UnlockedDefinitions(new UnlockedDefinitions.Shape(ItemType.LPC, ModifierScope.LPC,
            UNIQUES_PATH, COMMON_ID, RARE_ID, "DRM-unlocked LPC", "base_wing", POOL, baseWingId -> UnlockedLpcSpecs.baseSpec(baseWingId) != null,
            "Unique LPC"));
    public static final CorruptionImplicitPool IMPLICITS = new CorruptionImplicitPool(IMPLICITS_PATH, ModifierScope.LPC,
            Logger.getLogger(UnlockedLpcs.class));
    public static final UnlockedCatalogue CATALOGUE = new UnlockedCatalogue(DEFINITIONS, POOL, IMPLICITS,
            new UnlockedCatalogue.DropRules(DropType.UNLOCKED_LPC, RATE_ID, FleetFittings::fittedWings, UnlockedLpcs::dropWeight),
            baseWingId -> canWrap(UnlockedLpcSpecs.baseSpec(baseWingId)));
    public static final UnlockedItemSupport SUPPORT = new UnlockedItemSupport(new UnlockedItemSupport.Shape(ItemType.LPC,
            UnlockedLpcFitting.INSTANCE, SAVE_ALIAS, UnlockedLpc::new, UnlockedLpc::new, "unlockedLpc.storage.mounted", "unlockedLpc.storage.chip"));
    public static final UnlockedDataRules DATA_RULES = new UnlockedDataRules(new UnlockedDataRules.Shape(ModifierScope.LPC, POOL, DEFINITIONS,
            IMPLICITS_PATH, "the DRM-unlocked LPC corruption pool", UnlockedLpcSpecs::isUnlockedLpcId, EXCLUSIONS, "DRM-unlocked LPC"));
    public static final CodexModifierPage CODEX_PAGE = new CodexModifierPage("exiledSector_unlockedLpcModifiers", "unlockedLpc.codex.title",
            ItemDefinition.FALLBACK_ICON, ItemType.LPC, () -> UnlockedModifierCodex.rows(POOL, CONDITION_KEY_PREFIX));

    private UnlockedLpcs() {
    }

    public static void loadItems() {
        EXCLUSIONS.load();
        CATALOGUE.load();
    }

    public static boolean canWrap(FighterWingSpecAPI spec) {
        if (spec == null || spec.getId() == null || UnlockedLpcSpecs.isUnlockedLpcId(spec.getId()) || EXCLUSIONS.get().contains(spec.getId())) {
            return false;
        }
        for (String tag : NEVER_WRAPPED_TAGS) {
            if (spec.hasTag(tag)) {
                return false;
            }
        }
        return true;
    }

    static double dropWeight(String wingId) {
        FighterWingSpecAPI baseSpec = UnlockedLpcSpecs.baseSpec(wingId);
        return canWrap(baseSpec) ? Math.max(1f, baseSpec.getOpCost(null)) : 0d;
    }
}
