package exiledsector.items.weapon;

import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.items.ItemDefinition;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.ModifierScope;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierLine;
import exiledsector.modifiers.ModifierSlot;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

public final class WeaponModifierPool {

    public static final String PATH = ExiledSector.configPath("weapon_modifiers.csv");
    static final String WEIGHT_COLUMN = "weight";
    static final String REQUIRES_COLUMN = "requires";
    private static final Logger LOG = Logger.getLogger(WeaponModifierPool.class);
    private static final AtomicReference<Catalogue> LOADED = new AtomicReference<>(Catalogue.EMPTY);
    private static final Map<String, Widened> DEFINITIONS_BY_BASE_WEAPON = new ConcurrentHashMap<>();

    private record Widened(ItemDefinition registered, ItemDefinition widened) {
    }

    record Catalogue(List<PoolEntry> prefixes, List<PoolEntry> suffixes, Map<String, WeaponRequirements> requirementsByModifierId,
                     Map<String, WeaponRequirements> requirementsByEffect) {

        static final Catalogue EMPTY = new Catalogue(List.of(), List.of(), Map.of(), Map.of());
    }

    private WeaponModifierPool() {
    }

    public static void load() {
        ModCsv.load("id", PATH, LOG, WeaponModifierPool::register);
    }

    public static void register(JSONArray rows) throws JSONException {
        ItemModifiers.registerPart(ModifierScope.WEAPON, rows, PATH);
        List<PoolEntry> prefixes = new ArrayList<>();
        List<PoolEntry> suffixes = new ArrayList<>();
        Map<String, WeaponRequirements> requirementsByModifierId = new LinkedHashMap<>();
        Map<String, WeaponRequirements> requirementsByEffect = new LinkedHashMap<>();
        CsvRows.forEachRow(rows, PATH, LOG, (index, row) -> {
            String modifierId = ModCsv.text(row, "id");
            Modifier modifier = ItemModifiers.get(modifierId);
            if (modifier == null) {
                return;
            }
            WeaponRequirements requirements = WeaponRequirements.parse(ModCsv.text(row, REQUIRES_COLUMN));
            float weight = parsedWeight(modifierId, ModCsv.text(row, WEIGHT_COLUMN));
            PoolEntry entry = new PoolEntry(modifier, weight);
            if (modifier.slot() == ModifierSlot.PREFIX) {
                prefixes.add(entry);
            } else if (modifier.slot() == ModifierSlot.SUFFIX) {
                suffixes.add(entry);
            } else {
                throw new IllegalArgumentException(modifierId + " is a " + modifier.slot().id() + "; " + PATH + " holds prefixes and suffixes");
            }
            requirementsByModifierId.put(modifierId, requirements);
            if (!requirements.requirements().isEmpty()) {
                modifier.lines().forEach(line -> requirementsByEffect.put(line.effectName(), requirements));
            }
        });
        LOADED.set(new Catalogue(List.copyOf(prefixes), List.copyOf(suffixes), Collections.unmodifiableMap(requirementsByModifierId),
                Collections.unmodifiableMap(requirementsByEffect)));
        DEFINITIONS_BY_BASE_WEAPON.clear();
    }

    static float parsedWeight(String modifierId, String weightText) {
        try {
            float weight = Float.parseFloat(weightText);
            if (weight > 0f) {
                return weight;
            }
        } catch (NumberFormatException e) {
            LOG.debug("Weight \"" + weightText + "\" of " + modifierId + " is not a number", e);
        }
        throw new IllegalArgumentException(modifierId + " needs a positive " + WEIGHT_COLUMN + ", not \"" + weightText + "\"");
    }

    public static WeaponRequirements requirements(String modifierId) {
        return LOADED.get().requirementsByModifierId().getOrDefault(modifierId, WeaponRequirements.NONE);
    }

    public static boolean canRoll(Modifier modifier, WeaponSpecAPI baseSpec) {
        WeaponRequirements requirements = requirements(modifier.id());
        return requirements.requirements().isEmpty() || requirements.allow(baseSpec);
    }

    public static boolean canRollImplicit(Modifier implicit, WeaponSpecAPI baseSpec) {
        if (!canRoll(implicit, baseSpec)) {
            return false;
        }
        Map<String, WeaponRequirements> requirementsByEffect = LOADED.get().requirementsByEffect();
        for (ModifierLine line : implicit.lines()) {
            WeaponRequirements requirements = requirementsByEffect.get(line.effectName());
            if (requirements != null && !requirements.allow(baseSpec)) {
                return false;
            }
        }
        return true;
    }

    public static List<PoolEntry> prefixes() {
        return LOADED.get().prefixes();
    }

    public static List<PoolEntry> suffixes() {
        return LOADED.get().suffixes();
    }

    static List<PoolEntry> rollableOn(List<PoolEntry> pool, WeaponSpecAPI baseSpec) {
        return pool.stream().filter(entry -> canRoll(entry.modifier(), baseSpec)).toList();
    }

    static List<PoolEntry> conditionalOn(List<PoolEntry> pool, WeaponSpecAPI baseSpec) {
        return pool.stream().filter(entry -> !requirements(entry.modifier().id()).requirements().isEmpty()
                && requirements(entry.modifier().id()).allow(baseSpec)).toList();
    }

    public static boolean rollsFromPool(ItemDefinition definition) {
        return definition != null && (UnlockedWeaponDefinitions.COMMON_ID.equals(definition.id())
                || UnlockedWeaponDefinitions.RARE_ID.equals(definition.id()));
    }

    public static ItemDefinition forBaseWeapon(ItemDefinition definition, String baseWeaponId) {
        WeaponSpecAPI baseSpec = rollsFromPool(definition) ? UnlockedWeaponSpecs.baseSpec(baseWeaponId) : null;
        if (baseSpec == null) {
            return definition;
        }
        String cacheKey = definition.id() + "|" + baseWeaponId;
        Widened cached = DEFINITIONS_BY_BASE_WEAPON.get(cacheKey);
        if (cached == null || cached.registered() != definition) {
            cached = new Widened(definition, withPools(definition, widened(definition.prefixes(), conditionalOn(prefixes(), baseSpec)),
                    widened(definition.suffixes(), conditionalOn(suffixes(), baseSpec))));
            DEFINITIONS_BY_BASE_WEAPON.put(cacheKey, cached);
        }
        return cached.widened();
    }

    private static List<PoolEntry> widened(List<PoolEntry> registeredPool, List<PoolEntry> conditionalEntries) {
        if (conditionalEntries.isEmpty()) {
            return registeredPool;
        }
        List<PoolEntry> pool = new ArrayList<>(registeredPool);
        for (PoolEntry entry : conditionalEntries) {
            if (pool.stream().noneMatch(existing -> existing.modifier().id().equals(entry.modifier().id()))) {
                pool.add(entry);
            }
        }
        return List.copyOf(pool);
    }

    static ItemDefinition withPools(ItemDefinition definition, List<PoolEntry> prefixes, List<PoolEntry> suffixes) {
        return new ItemDefinition(definition.id(), definition.hullItemType(), definition.name(), definition.icon(), definition.rarity(),
                definition.unique(), definition.description(), prefixes, suffixes, definition.uniqueModifiers(), definition.unlock(),
                definition.type(), definition.subtype(), definition.uniqueSources(), definition.socketLimit(), definition.mechanic(),
                definition.volume(), definition.crew());
    }
}
