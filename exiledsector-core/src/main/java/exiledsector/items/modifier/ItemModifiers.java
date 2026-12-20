package exiledsector.items.modifier;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.i18n.Translation;
import exiledsector.data.CsvRows;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemEffects;
import exiledsector.items.ItemType;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierEffects;
import exiledsector.modifiers.ModifierLine;
import exiledsector.modifiers.ModifierSlot;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import java.util.regex.Pattern;

public final class ItemModifiers {

    static final String DATA_FILE = "item_modifiers.csv";
    public static final String REFERENCE_MARK = "@";
    public static final Pattern ID_PATTERN = Pattern.compile("[A-Za-z0-9_]+");
    public static final String EXCLUSIVE_GROUPS_COLUMN = "exclusive_groups";
    public static final String TAGS_COLUMN = "tags";
    public static final String TAGLESS = "none";
    private static final Logger LOG = Logger.getLogger(ItemModifiers.class);
    private static final AtomicReference<Catalogue> LOADED = new AtomicReference<>(Catalogue.EMPTY);
    private static final AtomicReference<Catalogue> SHIP_ITEM_PART = new AtomicReference<>(Catalogue.EMPTY);
    private static final Map<ModifierScope, Catalogue> PARTS_BY_SCOPE = new EnumMap<>(ModifierScope.class);

    private record Catalogue(Map<String, Modifier> modifiersById, Map<String, String> namesById, Map<String, Set<ModifierScope>> scopesById,
                             Map<String, Set<String>> exclusiveGroupsById) {
        static final Catalogue EMPTY = new Catalogue(Map.of(), Map.of(), Map.of(), Map.of());

        static Catalogue merged(Catalogue first, Catalogue second) {
            if (second.modifiersById().isEmpty()) {
                return first;
            }
            Map<String, Modifier> modifiersById = new LinkedHashMap<>(first.modifiersById());
            Map<String, String> namesById = new LinkedHashMap<>(first.namesById());
            Map<String, Set<ModifierScope>> scopesById = new LinkedHashMap<>(first.scopesById());
            Map<String, Set<String>> exclusiveGroupsById = new LinkedHashMap<>(first.exclusiveGroupsById());
            second.modifiersById().forEach((modifierId, modifier) -> {
                if (modifiersById.putIfAbsent(modifierId, modifier) == null) {
                    scopesById.put(modifierId, second.scopesById().get(modifierId));
                    String englishName = second.namesById().get(modifierId);
                    if (englishName != null) {
                        namesById.put(modifierId, englishName);
                    }
                    Set<String> exclusiveGroups = second.exclusiveGroupsById().get(modifierId);
                    if (exclusiveGroups != null) {
                        exclusiveGroupsById.put(modifierId, exclusiveGroups);
                    }
                }
            });
            return new Catalogue(Collections.unmodifiableMap(modifiersById), Collections.unmodifiableMap(namesById),
                    Collections.unmodifiableMap(scopesById), Collections.unmodifiableMap(exclusiveGroupsById));
        }
    }

    private ItemModifiers() {
    }

    public static String dataPath() {
        return ExiledSector.configPath(DATA_FILE);
    }

    public static void load() {
        ModCsv.load("id", dataPath(), LOG, ItemModifiers::register);
    }

    public static void register(JSONArray rows) throws JSONException {
        SHIP_ITEM_PART.set(catalogueOf(rows, dataPath(), itemTypes -> true));
        mergeParts();
    }

    public static void registerPart(ModifierScope scope, JSONArray rows, String sourcePath) throws JSONException {
        Catalogue part = catalogueOf(rows, sourcePath, scopes -> scopes.equals(Set.of(scope)),
                SHIP_ITEM_PART.get().modifiersById().keySet());
        synchronized (PARTS_BY_SCOPE) {
            PARTS_BY_SCOPE.put(scope, part);
        }
        mergeParts();
    }

    private static void mergeParts() {
        synchronized (PARTS_BY_SCOPE) {
            Catalogue merged = SHIP_ITEM_PART.get();
            for (Catalogue part : PARTS_BY_SCOPE.values()) {
                merged = Catalogue.merged(merged, part);
            }
            LOADED.set(merged);
        }
    }

    private static Catalogue catalogueOf(JSONArray rows, String sourcePath, Predicate<Set<ModifierScope>> allowedScopes) throws JSONException {
        return catalogueOf(rows, sourcePath, allowedScopes, Set.of());
    }

    private static Catalogue catalogueOf(JSONArray rows, String sourcePath, Predicate<Set<ModifierScope>> allowedScopes, Set<String> takenIds)
            throws JSONException {
        Map<String, Modifier> modifiersById = new LinkedHashMap<>();
        Map<String, String> namesById = new LinkedHashMap<>();
        Map<String, Set<ModifierScope>> scopesById = new LinkedHashMap<>();
        Map<String, Set<String>> exclusiveGroupsById = new LinkedHashMap<>();
        CsvRows.forEachRow(rows, sourcePath, LOG, (index, row) -> {
            Modifier modifier = parse(row);
            Set<ModifierScope> scopes = parseScopes(modifier.id(), ModCsv.text(row, "scopes"));
            if (!allowedScopes.test(scopes)) {
                throw new IllegalArgumentException(modifier.id() + " lists item types " + scopes.stream().map(ModifierScope::id).toList()
                        + ", which do not belong in this file");
            }
            rejectMismatchedSizes(modifier, scopes);
            if (takenIds.contains(modifier.id()) || modifiersById.putIfAbsent(modifier.id(), modifier) != null) {
                throw new IllegalArgumentException(modifier.id() + " is listed more than once");
            }
            scopesById.put(modifier.id(), scopes);
            String englishName = ModCsv.text(row, "name");
            if (!englishName.isEmpty()) {
                namesById.put(modifier.id(), englishName);
            }
            Set<String> exclusiveGroups = parseExclusiveGroups(modifier.id(), ModCsv.text(row, EXCLUSIVE_GROUPS_COLUMN));
            if (!exclusiveGroups.isEmpty()) {
                exclusiveGroupsById.put(modifier.id(), exclusiveGroups);
            }
        });
        return new Catalogue(Collections.unmodifiableMap(modifiersById), Collections.unmodifiableMap(namesById),
                Collections.unmodifiableMap(scopesById), Collections.unmodifiableMap(exclusiveGroupsById));
    }

    static void rejectMismatchedSizes(Modifier modifier, Set<ModifierScope> scopes) {
        boolean weaponsOnly = scopes.equals(Set.of(ModifierScope.WEAPON));
        for (ModifierLine line : modifier.lines()) {
            if (line.scalesWithWeaponSize() && !weaponsOnly) {
                throw new IllegalArgumentException(modifier.id() + " gives " + line.effectName()
                        + " small/medium/large values, which only modifiers rolling on " + ModifierScope.WEAPON.id() + " alone can have");
            }
            if (line.scalesWithHullSize() && scopes.contains(ModifierScope.WEAPON)) {
                throw new IllegalArgumentException(modifier.id() + " gives " + line.effectName() + " hull size values, but rolls on "
                        + ModifierScope.WEAPON.id() + ", whose values are small/medium/large");
            }
            if (line.scalesWithHullSize() && scopes.contains(ModifierScope.LPC)) {
                throw new IllegalArgumentException(modifier.id() + " gives " + line.effectName() + " hull size values, but rolls on "
                        + ModifierScope.LPC.id() + ", whose values are one range for every wing");
            }
        }
    }

    static Set<String> parseExclusiveGroups(String modifierId, String groupsText) {
        Set<String> groups = new LinkedHashSet<>();
        for (String group : CsvRows.entries(groupsText)) {
            if (!ID_PATTERN.matcher(group).matches()) {
                throw new IllegalArgumentException(modifierId + " lists exclusive group \"" + group + "\"; it must be letters, digits and underscores");
            }
            groups.add(group);
        }
        return Collections.unmodifiableSet(groups);
    }

    public static Modifier parse(JSONObject row) {
        String modifierId = ModCsv.text(row, "id");
        if (!ID_PATTERN.matcher(modifierId).matches()) {
            throw new IllegalArgumentException("id \"" + modifierId + "\" must be letters, digits and underscores");
        }
        String slotText = ModCsv.text(row, "affix");
        ModifierSlot slot = ModifierSlot.byIdOrNull(slotText);
        if (slot == null) {
            throw new IllegalArgumentException(modifierId + " has slot \"" + slotText + "\"; expected implicit, prefix, suffix or unique");
        }
        ModifierEffects effects = effectsForListedTypes(ModCsv.text(row, "scopes"));
        List<ModifierLine> lines = parseLines(modifierId, slot, effects, ModCsv.text(row, "lines"));
        List<String> tags = CsvRows.entries(ModCsv.text(row, TAGS_COLUMN));
        boolean tagless = tags.equals(List.of(TAGLESS));
        return new Modifier(modifierId, slot, lines, tagless ? Set.of() : parseTags(modifierId, tags), tagless);
    }

    static Set<String> parseTags(String modifierId, List<String> tags) {
        Set<String> parsedTags = new LinkedHashSet<>();
        for (String tag : tags) {
            if (tag.equals(TAGLESS)) {
                throw new IllegalArgumentException(modifierId + " lists " + TAGLESS + " beside other tags; " + TAGLESS + " marks a modifier with no tags");
            }
            if (!ID_PATTERN.matcher(tag).matches()) {
                throw new IllegalArgumentException(modifierId + " lists tag \"" + tag + "\"; it must be letters, digits and underscores");
            }
            parsedTags.add(tag);
        }
        return parsedTags;
    }

    public static Set<ModifierScope> parseScopes(String modifierId, String itemTypesText) {
        Set<ModifierScope> scopes = EnumSet.noneOf(ModifierScope.class);
        for (String scopeText : CsvRows.entries(itemTypesText)) {
            ModifierScope scope = ModifierScope.byIdOrNull(scopeText);
            if (scope == null) {
                throw new IllegalArgumentException(modifierId + " lists item type \"" + scopeText + "\"; expected " + ModifierScope.ids());
            }
            scopes.add(scope);
        }
        if (scopes.isEmpty()) {
            throw new IllegalArgumentException(modifierId + " needs at least one item type in item_types");
        }
        return Collections.unmodifiableSet(scopes);
    }

    public static Set<ItemType> itemTypesOf(Set<ModifierScope> scopes) {
        Set<ItemType> itemTypes = EnumSet.noneOf(ItemType.class);
        scopes.forEach(scope -> itemTypes.add(scope.itemType()));
        return Collections.unmodifiableSet(itemTypes);
    }

    private static ModifierEffects effectsForListedTypes(String itemTypesText) {
        Set<ModifierScope> scopes;
        try {
            scopes = parseScopes("", itemTypesText);
        } catch (IllegalArgumentException e) {
            return ItemEffects.SKILL_EFFECTS;
        }
        return ItemEffects.forTypes(itemTypesOf(scopes));
    }

    private static List<ModifierLine> parseLines(String modifierId, ModifierSlot slot, ModifierEffects effects, String linesText) {
        List<ModifierLine> lines = new ArrayList<>();
        for (String lineText : CsvRows.entries(linesText)) {
            ModifierLine.Parsed parsed = ModifierLine.parse(lineText);
            if (parsed.trailingField() != null) {
                throw new IllegalArgumentException(modifierId + " line \"" + lineText + "\" has a weight; weights belong on the pool entry");
            }
            if (slot == ModifierSlot.IMPLICIT && parsed.line().scalesWithHullSize()) {
                throw new IllegalArgumentException(modifierId + " is an implicit, so " + parsed.line().effectName() + " must roll a min:max range");
            }
            String effectName = ItemDefinition.currentEffectName(parsed.line().effectName(), effects);
            if (effectName == null) {
                throw new IllegalArgumentException(modifierId + " uses " + parsed.line().effectName() + ", which is not a skill effect");
            }
            if (lines.stream().anyMatch(existing -> existing.effectName().equals(effectName))) {
                throw new IllegalArgumentException(modifierId + " lists " + effectName + " more than once");
            }
            lines.add(parsed.line().named(effectName));
        }
        return lines;
    }

    public static boolean isReference(String entryText) {
        return entryText.startsWith(REFERENCE_MARK);
    }

    public static Modifier referenced(String referenceId, ModifierSlot expectedSlot, ModifierScope scope) {
        Modifier modifier = get(referenceId);
        if (modifier == null) {
            throw new IllegalArgumentException("no modifier " + referenceId + " in " + dataPath());
        }
        if (modifier.slot() != expectedSlot) {
            throw new IllegalArgumentException("modifier " + referenceId + " is in the " + modifier.slot().id() + " slot, not the " + expectedSlot.id() + " slot");
        }
        if (scope != null && !scopes(referenceId).contains(scope)) {
            throw new IllegalArgumentException("modifier " + referenceId + " does not roll on the " + scope.id() + " item type");
        }
        return modifier;
    }

    public static Modifier get(String modifierId) {
        return modifierId == null ? null : LOADED.get().modifiersById().get(modifierId);
    }

    public static Set<ModifierScope> scopes(String modifierId) {
        return modifierId == null ? Set.of() : LOADED.get().scopesById().getOrDefault(modifierId, Set.of());
    }

    public static Set<String> exclusiveGroups(String modifierId) {
        return modifierId == null ? Set.of() : LOADED.get().exclusiveGroupsById().getOrDefault(modifierId, Set.of());
    }

    public static boolean rollsOn(String modifierId, ItemDefinition definition) {
        return scopes(modifierId).stream().anyMatch(scope -> scope.covers(definition));
    }

    public static Collection<Modifier> all() {
        return LOADED.get().modifiersById().values();
    }

    public static boolean hasName(String modifierId) {
        return modifierId != null && LOADED.get().namesById().containsKey(modifierId);
    }

    public static String name(String modifierId) {
        String englishName = modifierId == null ? null : LOADED.get().namesById().get(modifierId);
        return englishName == null ? null : Translation.data("socketable.modifier." + modifierId, englishName);
    }

    public static Modifier namedForEffect(String effectName, ModifierSlot slot) {
        Catalogue catalogue = LOADED.get();
        Modifier sameId = catalogue.modifiersById().get(effectName);
        if (sameId != null && sameId.slot() == slot && catalogue.namesById().containsKey(effectName)) {
            return sameId;
        }
        for (Modifier modifier : catalogue.modifiersById().values()) {
            if (modifier.slot() == slot && !modifier.isHybrid() && modifier.line().effectName().equals(effectName)
                    && catalogue.namesById().containsKey(modifier.id()) && !ModifierSources.isReserved(modifier.id())) {
                return modifier;
            }
        }
        return null;
    }
}
