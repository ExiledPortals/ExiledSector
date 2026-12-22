package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.CorruptionImplicitPool;
import exiledsector.items.modifier.ModifierScope;
import exiledsector.items.unlocked.UnlockedCatalogue;
import exiledsector.items.unlocked.UnlockedDataRules;
import exiledsector.items.unlocked.UnlockedDefinitions;
import exiledsector.items.unlocked.UnlockedExclusions;
import exiledsector.items.unlocked.UnlockedItemSupport;
import exiledsector.items.unlocked.UnlockedModifierCodex;
import exiledsector.items.unlocked.UnlockedModifierEffects;
import exiledsector.items.unlocked.UnlockedModifierPool;
import exiledsector.loot.DropType;
import exiledsector.loot.FleetFittings;
import exiledsector.ui.inspect.CodexModifierPage;
import org.apache.log4j.Logger;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public final class UnlockedWeapons {

    public static final String MODIFIERS_PATH = ExiledSector.configPath("weapon_modifiers.csv");
    public static final String UNIQUES_PATH = ExiledSector.configPath("unique_weapons.csv");
    public static final String IMPLICITS_PATH = ExiledSector.configPath("unlocked_weapon_corruption_implicits.csv");
    public static final String EXCLUSIONS_PATH = ExiledSector.configPath("unlocked_weapon_exclusions.csv");
    public static final String EXCLUSIONS_COLUMN = "weapon";
    public static final String COMMON_ID = "unlocked_weapon_common";
    public static final String RARE_ID = "unlocked_weapon_rare";
    public static final String RATE_ID = "unlocked_weapon";
    public static final String SAVE_ALIAS = "exiledSector.UnlockedWeapon";
    static final String CONDITION_KEY_PREFIX = "unlockedWeapon.condition.";
    private static final Set<WeaponType> WRAPPED_TYPES = EnumSet.of(WeaponType.BALLISTIC, WeaponType.ENERGY, WeaponType.MISSILE);

    public static final UnlockedExclusions EXCLUSIONS = new UnlockedExclusions(EXCLUSIONS_PATH, EXCLUSIONS_COLUMN);
    public static final UnlockedModifierEffects EFFECTS = new UnlockedModifierEffects(ItemType.WEAPON, List.of(UnlockedWeaponModifier.values()));
    public static final UnlockedModifierPool<WeaponSpecAPI> POOL = new UnlockedModifierPool<>(new UnlockedModifierPool.Shape<>(ModifierScope.WEAPON,
            MODIFIERS_PATH, List.of(WeaponCondition.values()), "weapon", COMMON_ID, RARE_ID, UnlockedWeaponSpecs::baseSpec));
    public static final UnlockedDefinitions DEFINITIONS = new UnlockedDefinitions(new UnlockedDefinitions.Shape(ItemType.WEAPON, ModifierScope.WEAPON,
            UNIQUES_PATH, COMMON_ID, RARE_ID, "DRM-unlocked weapon", "base_weapon", POOL,
            baseWeaponId -> UnlockedWeaponSpecs.baseSpec(baseWeaponId) != null, "Unique weapon"));
    public static final CorruptionImplicitPool IMPLICITS = new CorruptionImplicitPool(IMPLICITS_PATH, ModifierScope.WEAPON,
            Logger.getLogger(UnlockedWeapons.class));
    public static final UnlockedCatalogue CATALOGUE = new UnlockedCatalogue(DEFINITIONS, POOL, IMPLICITS,
            new UnlockedCatalogue.DropRules(DropType.UNLOCKED_WEAPON, RATE_ID, FleetFittings::fittedWeapons, UnlockedWeapons::dropWeight),
            baseWeaponId -> canWrap(UnlockedWeaponSpecs.baseSpec(baseWeaponId)));
    public static final UnlockedItemSupport SUPPORT = new UnlockedItemSupport(new UnlockedItemSupport.Shape(ItemType.WEAPON,
            UnlockedWeaponFitting.INSTANCE, SAVE_ALIAS, UnlockedWeapon::new, UnlockedWeapon::new, "unlockedWeapon.storage.mounted",
            "unlockedWeapon.storage.chip"));
    public static final UnlockedDataRules DATA_RULES = new UnlockedDataRules(new UnlockedDataRules.Shape(ModifierScope.WEAPON, POOL, DEFINITIONS,
            IMPLICITS_PATH, "the DRM-unlocked weapon corruption pool", UnlockedWeaponSpecs::isUnlockedWeaponId, EXCLUSIONS, "DRM-unlocked weapon"));
    public static final CodexModifierPage CODEX_PAGE = new CodexModifierPage("exiledSector_unlockedWeaponModifiers", "unlockedWeapon.codex.title",
            ItemDefinition.FALLBACK_ICON, ItemType.WEAPON, () -> UnlockedModifierCodex.rows(POOL, CONDITION_KEY_PREFIX));

    private UnlockedWeapons() {
    }

    public static void loadItems() {
        EXCLUSIONS.load();
        EFFECTS.register();
        CATALOGUE.load();
    }

    public static boolean canWrap(WeaponSpecAPI spec) {
        if (spec == null || spec.getWeaponId() == null || UnlockedWeaponSpecs.isUnlockedWeaponId(spec.getWeaponId())
                || EXCLUSIONS.excluded(spec.getWeaponId())) {
            return false;
        }
        if (!WRAPPED_TYPES.contains(spec.getType()) || spec.getAIHints().contains(AIHints.SYSTEM)) {
            return false;
        }
        return !spec.getTags().contains(Tags.NO_DROP);
    }

    static double dropWeight(String weaponId) {
        WeaponSpecAPI baseSpec = UnlockedWeaponSpecs.baseSpec(weaponId);
        return canWrap(baseSpec) ? baseSpec.getOrdnancePointCost(null) : 0d;
    }
}
