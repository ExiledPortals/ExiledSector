package exiledsector.items.unlocked;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.items.ItemDataIntegrity;
import exiledsector.items.ItemDefinition;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.ModifierScope;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.modifier.Modifier;
import exiledsector.items.modifier.ModifierLine;
import exiledsector.items.modifier.ModifierSlot;
import exiledsector.items.unlocked.spec.SpecCondition;
import exiledsector.items.unlocked.spec.SpecRequirements;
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
import java.util.function.Function;

public final class UnlockedModifierPool<S> {

    public static final String WEIGHT_COLUMN = "weight";
    public static final String REQUIRES_COLUMN = "requires";
    private static final Logger LOG = Logger.getLogger(UnlockedModifierPool.class);

    public record Shape<S>(ModifierScope scope, String path, List<? extends SpecCondition<S>> conditions, String conditionNoun, String commonId,
                           String rareId, Function<String, S> baseSpecOf) {
    }

    private record Widened(ItemDefinition registered, ItemDefinition widened) {
    }

    private record Catalogue<S>(List<PoolEntry> prefixes, List<PoolEntry> suffixes, Map<String, SpecRequirements<S>> requirementsByModifierId,
                                Map<String, SpecRequirements<S>> requirementsByEffect) {
    }

    private final Shape<S> shape;
    private final AtomicReference<Catalogue<S>> loaded;
    private final Map<String, Widened> definitionsByBase = new ConcurrentHashMap<>();

    public UnlockedModifierPool(Shape<S> shape) {
        this.shape = shape;
        this.loaded = new AtomicReference<>(new Catalogue<>(List.of(), List.of(), Map.of(), Map.of()));
    }

    public String path() {
        return shape.path();
    }

    public void load() {
        ModCsv.load("id", shape.path(), LOG, this::register);
    }

    public SpecRequirements<S> parseRequirements(String requirementsText) {
        return SpecRequirements.parse(requirementsText, shape.conditions(), shape.conditionNoun());
    }

    public void register(JSONArray rows) throws JSONException {
        ItemModifiers.registerPart(shape.scope(), rows, shape.path());
        List<PoolEntry> prefixes = new ArrayList<>();
        List<PoolEntry> suffixes = new ArrayList<>();
        Map<String, SpecRequirements<S>> requirementsByModifierId = new LinkedHashMap<>();
        Map<String, SpecRequirements<S>> requirementsByEffect = new LinkedHashMap<>();
        CsvRows.forEachRow(rows, shape.path(), LOG, (index, row) -> {
            String modifierId = ModCsv.text(row, "id");
            Modifier modifier = ItemModifiers.get(modifierId);
            if (modifier == null) {
                return;
            }
            SpecRequirements<S> requirements = parseRequirements(ModCsv.text(row, REQUIRES_COLUMN));
            float weight = parsedWeight(modifierId, ModCsv.text(row, WEIGHT_COLUMN));
            if (!modifier.slot().isAffix()) {
                throw new IllegalArgumentException(modifierId + " is a " + modifier.slot().id() + "; " + shape.path() + " holds prefixes and suffixes");
            }
            if (weight > 0f) {
                (modifier.slot() == ModifierSlot.PREFIX ? prefixes : suffixes).add(new PoolEntry(modifier, weight));
            }
            requirementsByModifierId.put(modifierId, requirements);
            if (!requirements.isEmpty()) {
                modifier.lines().forEach(line -> requirementsByEffect.put(line.effectName(), requirements));
            }
        });
        loaded.set(new Catalogue<>(List.copyOf(prefixes), List.copyOf(suffixes), Collections.unmodifiableMap(requirementsByModifierId),
                Collections.unmodifiableMap(requirementsByEffect)));
        definitionsByBase.clear();
    }

    public void checkRows(ItemDataIntegrity integrity, JSONArray rows) throws JSONException {
        ModCsv.forEach(rows, (index, row) -> {
            int line = index + ItemDataIntegrity.FIRST_DATA_LINE;
            String modifierId = ModCsv.text(row, "id");
            ModifierSlot slot = ModifierSlot.byIdOrNull(ModCsv.text(row, "affix"));
            float weight = 0f;
            try {
                parseRequirements(ModCsv.text(row, REQUIRES_COLUMN));
                weight = parsedWeight(modifierId, ModCsv.text(row, WEIGHT_COLUMN));
            } catch (IllegalArgumentException e) {
                integrity.error(shape.path(), line, modifierId + ": " + e.getMessage());
            }
            if (slot != null && weight > 0f) {
                integrity.referencedModifier(shape.path(), line, shape.path(), modifierId, slot, shape.scope());
            }
        });
    }

    public static float parsedWeight(String modifierId, String weightText) {
        try {
            float weight = Float.parseFloat(weightText);
            if (weight >= 0f) {
                return weight;
            }
        } catch (NumberFormatException e) {
            LOG.debug(ExiledSector.LOG_PREFIX + "Weight \"" + weightText + "\" of " + modifierId + " is not a number", e);
        }
        throw new IllegalArgumentException(modifierId + " needs a " + WEIGHT_COLUMN + " of 0 or more, not \"" + weightText + "\"");
    }

    public SpecRequirements<S> requirements(String modifierId) {
        SpecRequirements<S> requirements = loaded.get().requirementsByModifierId().get(modifierId);
        return requirements == null ? SpecRequirements.none() : requirements;
    }

    public boolean canRoll(Modifier modifier, S baseSpec) {
        SpecRequirements<S> requirements = requirements(modifier.id());
        return requirements.isEmpty() || requirements.allow(baseSpec);
    }

    public boolean canRollImplicit(Modifier implicit, S baseSpec) {
        if (!canRoll(implicit, baseSpec)) {
            return false;
        }
        Map<String, SpecRequirements<S>> requirementsByEffect = loaded.get().requirementsByEffect();
        for (ModifierLine line : implicit.lines()) {
            SpecRequirements<S> requirements = requirementsByEffect.get(line.effectName());
            if (requirements != null && !requirements.allow(baseSpec)) {
                return false;
            }
        }
        return true;
    }

    public List<PoolEntry> prefixes() {
        return loaded.get().prefixes();
    }

    public List<PoolEntry> suffixes() {
        return loaded.get().suffixes();
    }

    public List<Modifier> rollableImplicits(List<Modifier> implicits, String baseId) {
        S baseSpec = shape.baseSpecOf().apply(baseId);
        return implicits.stream().filter(implicit -> canRollImplicit(implicit, baseSpec)).toList();
    }

    public List<PoolEntry> rollableOn(List<PoolEntry> pool, S baseSpec) {
        return pool.stream().filter(entry -> canRoll(entry.modifier(), baseSpec)).toList();
    }

    List<PoolEntry> conditionalOn(List<PoolEntry> pool, S baseSpec) {
        return pool.stream().filter(entry -> !requirements(entry.modifier().id()).isEmpty() && requirements(entry.modifier().id()).allow(baseSpec))
                .toList();
    }

    public boolean rollsFromPool(ItemDefinition definition) {
        return definition != null && (shape.commonId().equals(definition.id()) || shape.rareId().equals(definition.id()));
    }

    public ItemDefinition rolledDefinition(String definitionId, String rolledName) {
        return new ItemDefinition(definitionId, null, rolledName, ItemDefinition.FALLBACK_ICON, 1f, false, "", rollableOn(prefixes(), null),
                rollableOn(suffixes(), null), "", shape.scope().itemType(), null, List.of(), ItemDefinition.NO_SOCKET_LIMIT);
    }

    public ItemDefinition forBase(ItemDefinition definition, String baseId) {
        S baseSpec = rollsFromPool(definition) && baseId != null ? shape.baseSpecOf().apply(baseId) : null;
        if (baseSpec == null) {
            return definition;
        }
        String cacheKey = definition.id() + "|" + baseId;
        Widened cached = definitionsByBase.get(cacheKey);
        if (cached == null || cached.registered() != definition) {
            cached = new Widened(definition, withPools(definition, widened(definition.prefixes(), conditionalOn(prefixes(), baseSpec)),
                    widened(definition.suffixes(), conditionalOn(suffixes(), baseSpec))));
            definitionsByBase.put(cacheKey, cached);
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

    public static ItemDefinition withPools(ItemDefinition definition, List<PoolEntry> prefixes, List<PoolEntry> suffixes) {
        return new ItemDefinition(definition.id(), definition.hullItemType(), definition.name(), definition.icon(), definition.rarity(),
                definition.unique(), definition.description(), prefixes, suffixes, definition.uniqueModifiers(), definition.unlock(),
                definition.type(), definition.subtype(), definition.uniqueSources(), definition.socketLimit(), definition.mechanic(),
                definition.volume(), definition.crew());
    }
}
