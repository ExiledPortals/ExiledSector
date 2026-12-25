package exiledsector.items;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.domain.DomainContributions;
import exiledsector.domain.ExiledSectorDomain;
import exiledsector.items.drop.UniqueSource;
import exiledsector.items.modifier.CorruptionImplicitPool;
import exiledsector.items.modifier.CorruptionTier;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.ModifierReference;
import exiledsector.items.modifier.ModifierScope;
import exiledsector.items.modifier.PrototypeImplicits;
import exiledsector.items.modifier.ModifierEffects;
import exiledsector.items.modifier.ModifierLine;
import exiledsector.items.modifier.ModifierSlot;
import exiledsector.skills.tags.ThemeTagScope;
import exiledsector.skills.tags.ThemeTags;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

public final class ItemDataIntegrity {

    public enum Severity {ERROR, WARNING}

    public record Violation(Severity severity, String file, int line, String message) {

        @Override
        public String toString() {
            return severity + " " + file + " line " + line + ": " + message;
        }
    }

    static final String HYBRID_ID_PREFIX = "HYBRID_";
    public static final int FIRST_DATA_LINE = 2;
    static final String TAG_BESIDE_ANCESTOR = " beside its ancestor ";
    private static final List<ModifierScope> UNIQUE_SCOPES = List.of(ModifierScope.SECTION_ITEM, ModifierScope.UNIQUE_SUBROUTINE, ModifierScope.WEAPON,
            ModifierScope.LPC);
    private static final Logger LOG = Logger.getLogger(ItemDataIntegrity.class);
    private static final DomainContributions<ItemDataRules> RULES = DomainContributions.fromEveryDomain(ExiledSectorDomain::itemDataRules);

    public record ModifierRow(String id, ModifierSlot slot, Set<ModifierScope> scopes, List<String> effectNames, boolean named, int line,
                       String file) {
    }

    private final List<Violation> violations = new ArrayList<>();
    private final Map<String, ModifierRow> modifiersById = new LinkedHashMap<>();
    private final Set<String> referencedIds = new HashSet<>();
    private final Map<String, Integer> idsNeedingNames = new LinkedHashMap<>();
    private final Map<String, String> definitionSourcesById = new HashMap<>();
    private final Map<String, Reservation> reservationsById = new LinkedHashMap<>();

    record Reservation(String ownerId, String file, int line) {
    }

    @FunctionalInterface
    public interface IdRowCheck {
        void check(int line, String rowId, JSONObject row, boolean firstUse) throws JSONException;
    }

    static List<ItemDataRules> rules() {
        return RULES.all().stream().sorted(Comparator.comparing(ItemDataRules::scope)).toList();
    }

    public static boolean checksScope(ModifierScope scope) {
        return rulesFor(scope) != null;
    }

    private static ItemDataRules rulesFor(ModifierScope scope) {
        return RULES.all().stream().filter(rules -> rules.scope() == scope).findFirst().orElse(null);
    }

    public static void logLoaded() {
        try {
            JSONArray modifierRows = ModCsv.rows("id", ItemModifiers.dataPath());
            if (modifierRows == null) {
                return;
            }
            ItemDataIntegrity integrity = new ItemDataIntegrity();
            integrity.checkModifiers(modifierRows, ItemModifiers.dataPath());
            for (ItemDataRules rules : rules()) {
                rules.checkModifierFiles(integrity);
            }
            for (ItemDataRules rules : rules()) {
                rules.checkItemFiles(integrity);
            }
            List<Violation> violations = new ArrayList<>(integrity.finish());
            for (ItemDataRules rules : rules()) {
                violations.addAll(rules.checkSeparately(integrity.definitionSourcesById.keySet()));
            }
            for (Violation violation : violations) {
                if (violation.severity() == Severity.ERROR) {
                    LOG.error(ExiledSector.LOG_PREFIX + violation);
                } else {
                    LOG.warn(ExiledSector.LOG_PREFIX + violation);
                }
            }
        } catch (IOException | JSONException e) {
            LOG.error(ExiledSector.LOG_PREFIX + "Could not check the item data", e);
        }
    }

    public List<Violation> finish() {
        checkNames();
        checkReservations();
        checkReferences();
        return violations();
    }

    public List<Violation> violations() {
        return List.copyOf(violations);
    }

    public void clearViolations() {
        violations.clear();
    }

    public Map<String, ModifierRow> modifiersById() {
        return modifiersById;
    }

    public boolean isReferenced(String modifierId) {
        return referencedIds.contains(modifierId);
    }

    public void checkVolume(String file, int line, String definitionId, String volume) {
        if (!volume.isEmpty() && !ItemVolumes.isKnown(volume)) {
            error(file, line, definitionId + " names the volume \"" + volume + "\"; expected one of " + ItemVolumes.known().stream().sorted().toList());
        }
    }

    public void error(String file, int line, String message) {
        violations.add(new Violation(Severity.ERROR, file, line, message));
    }

    public void warning(String file, int line, String message) {
        violations.add(new Violation(Severity.WARNING, file, line, message));
    }

    public void checkModifiers(JSONArray rows, String file) throws JSONException {
        ModCsv.forEach(rows, (index, row) -> {
            int line = index + FIRST_DATA_LINE;
            String modifierId = ModCsv.text(row, "id");
            if (modifierId.isEmpty()) {
                error(file, line, "the row has no id");
                return;
            }
            if (!ItemModifiers.ID_PATTERN.matcher(modifierId).matches()) {
                error(file, line, "id \"" + modifierId + "\" must be letters, digits and underscores");
            }
            ModifierRow earlier = modifiersById.get(modifierId);
            if (earlier != null) {
                error(file, line, "id " + modifierId + " is already used on line " + earlier.line()
                        + (earlier.file().equals(file) ? "" : " of " + earlier.file()));
                return;
            }
            String slotText = ModCsv.text(row, "affix");
            ModifierSlot slot = ModifierSlot.byIdOrNull(slotText);
            if (slot == null) {
                error(file, line, modifierId + " has slot \"" + slotText + "\"; expected implicit, prefix, suffix or unique");
            }
            Set<ModifierScope> scopes = checkScopes(file, line, modifierId, ModCsv.text(row, "scopes"));
            checkScopeSlots(file, line, modifierId, scopes, slot);
            if (scopes.contains(ModifierScope.UNIQUE_SUBROUTINE) && slot != null && slot != ModifierSlot.UNIQUE) {
                error(file, line, modifierId + " rolls on " + ModifierScope.UNIQUE_SUBROUTINE.id() + ", so its slot must be "
                        + ModifierSlot.UNIQUE.id());
            }
            if (slot == ModifierSlot.UNIQUE && !UNIQUE_SCOPES.containsAll(scopes)) {
                error(file, line, modifierId + " is a unique modifier, so it only rolls on "
                        + UNIQUE_SCOPES.stream().map(ModifierScope::id).collect(Collectors.joining(" or ")));
            }
            if (scopes.contains(ModifierScope.DOCTRINE) && slot != null && slot != ModifierSlot.PREFIX) {
                error(file, line, modifierId + " rolls on " + ModifierScope.DOCTRINE.id() + ", so its slot must be " + ModifierSlot.PREFIX.id());
            }
            List<ModifierLine> parsedLines = new ArrayList<>();
            List<String> effectNames = checkLines(file, line, modifierId, slot, effectsFor(file, line, scopes), ModCsv.text(row, "lines"),
                    parsedLines);
            for (ItemDataRules rules : rules()) {
                rules.checkModifierRow(this, file, line, modifierId, scopes, parsedLines);
            }
            checkIdConvention(file, line, modifierId, effectNames);
            checkTags(file, line, modifierId, row, scopes);
            modifiersById.put(modifierId, new ModifierRow(modifierId, slot, scopes, effectNames,
                    !ModCsv.text(row, "name").isEmpty(), line, file));
        });
    }

    private void checkScopeSlots(String file, int line, String modifierId, Set<ModifierScope> scopes, ModifierSlot slot) {
        if (scopes.contains(ModifierScope.SUBROUTINE) && slot != null && slot != ModifierSlot.IMPLICIT) {
            error(file, line, modifierId + " rolls on " + ModifierScope.SUBROUTINE.id() + ", but subroutines only roll corrupted implicits");
        }
        if (scopes.contains(ModifierScope.WORMHOLE_ANCHOR)) {
            error(file, line, modifierId + " rolls on " + ModifierScope.WORMHOLE_ANCHOR.id() + ", but wormhole anchors do not roll modifiers");
        }
    }

    private Set<ModifierScope> checkScopes(String file, int line, String modifierId, String itemTypesText) {
        try {
            return ItemModifiers.parseScopes(modifierId, itemTypesText);
        } catch (IllegalArgumentException e) {
            error(file, line, e.getMessage());
            return Set.of();
        }
    }

    private ModifierEffects effectsFor(String file, int line, Set<ModifierScope> scopes) {
        try {
            return ItemEffects.forTypes(ItemModifiers.itemTypesOf(scopes));
        } catch (IllegalArgumentException e) {
            error(file, line, e.getMessage());
            return ItemEffects.SKILL_EFFECTS;
        }
    }

    private List<String> checkLines(String file, int line, String modifierId, ModifierSlot slot, ModifierEffects effects, String linesText,
                                    List<ModifierLine> parsedLines) {
        List<String> effectNames = new ArrayList<>();
        for (String lineText : CsvRows.entries(linesText)) {
            ModifierLine.Parsed parsed;
            try {
                parsed = ModifierLine.parse(lineText);
            } catch (IllegalArgumentException e) {
                error(file, line, modifierId + ": " + e.getMessage());
                continue;
            }
            String effectName = parsed.line().effectName();
            if (parsed.trailingField() != null) {
                error(file, line, modifierId + " line \"" + lineText + "\" has a weight; weights belong on the pool entry");
            }
            if (slot == ModifierSlot.IMPLICIT && parsed.line().scalesWithHullSize()) {
                error(file, line, modifierId + " is an implicit, so " + effectName + " must roll a min:max range");
            }
            parsedLines.add(parsed.line());
            checkEffectName(file, line, modifierId, effects, effectName);
            if (effectNames.contains(effectName)) {
                error(file, line, modifierId + " lists " + effectName + " more than once");
            }
            effectNames.add(effectName);
        }
        if (effectNames.isEmpty()) {
            error(file, line, modifierId + " has no lines");
        }
        return effectNames;
    }

    public void checkEffectName(String file, int line, String modifierId, ModifierEffects effects, String effectName) {
        String currentName = effects.currentName(effectName);
        if (currentName == null) {
            error(file, line, modifierId + " uses " + effectName + ", which is not a skill effect");
        } else if (!currentName.equals(effectName)) {
            error(file, line, modifierId + " uses the old effect name " + effectName + "; use " + currentName);
        }
    }

    private void checkIdConvention(String file, int line, String modifierId, List<String> effectNames) {
        if (effectNames.size() == 1) {
            String effectName = effectNames.get(0);
            if (!modifierId.equals(effectName) && !modifierId.startsWith(effectName + "_")) {
                error(file, line, modifierId + " has one effect, so its id must be " + effectName + " or " + effectName + "_<QUALIFIER>");
            }
        } else if (effectNames.size() > 1 && !modifierId.startsWith(HYBRID_ID_PREFIX)) {
            error(file, line, modifierId + " has several effects, so its id must start with " + HYBRID_ID_PREFIX);
        }
    }

    private void checkTags(String file, int line, String modifierId, JSONObject row, Set<ModifierScope> scopes) {
        if (!row.has(ItemModifiers.TAGS_COLUMN)) {
            return;
        }
        List<String> tags = CsvRows.entries(ModCsv.text(row, ItemModifiers.TAGS_COLUMN));
        if (tags.isEmpty()) {
            error(file, line, modifierId + " has no tags; list its theme tags, or " + ItemModifiers.TAGLESS + " for a tagless modifier");
            return;
        }
        if (tags.equals(List.of(ItemModifiers.TAGLESS))) {
            return;
        }
        ThemeTagScope tagScope = scopes.contains(ModifierScope.STAR_CHART) ? ThemeTagScope.STAR_CHART : ThemeTagScope.SHIP;
        for (String tag : tags) {
            if (tag.equals(ItemModifiers.TAGLESS)) {
                error(file, line, modifierId + " lists " + ItemModifiers.TAGLESS + " beside other tags; " + ItemModifiers.TAGLESS
                        + " marks a modifier with no tags");
            } else if (!ThemeTags.isThemeTag(tag)) {
                error(file, line, modifierId + " lists the tag \"" + tag + "\", which is not in " + ThemeTags.PATH);
            } else if (!ThemeTags.allows(tag, tagScope)) {
                error(file, line, modifierId + " lists the tag \"" + tag + "\", which is not a " + tagScope.id() + " tag in " + ThemeTags.PATH);
            }
            for (String ancestor : ThemeTags.ancestorsListedBeside(tag, tags)) {
                warning(file, line, modifierId + " lists the tag \"" + tag + "\"" + TAG_BESIDE_ANCESTOR + "\"" + ancestor + "\", which it already counts as");
            }
        }
    }

    public Map<String, Integer> forEachIdRow(JSONArray rows, String file, String idColumn, IdRowCheck check) throws JSONException {
        Map<String, Integer> firstLinesById = new HashMap<>();
        ModCsv.forEach(rows, (index, row) -> {
            int line = index + FIRST_DATA_LINE;
            String rowId = ModCsv.text(row, idColumn);
            if (rowId.isEmpty()) {
                error(file, line, "the row has no id");
                return;
            }
            Integer earlierLine = firstLinesById.putIfAbsent(rowId, line);
            if (earlierLine != null) {
                error(file, line, "id " + rowId + " is already used on line " + earlierLine);
            }
            check.check(line, rowId, row, earlierLine == null);
        });
        return firstLinesById;
    }

    public void checkChance(String file, int line, String rowId, String chanceName, String chanceText) {
        errorIfAny(file, line, CsvRows.chanceProblem(rowId, chanceName, chanceText));
    }

    public void checkTrueFalseOrBlank(String file, int line, String rowId, String flagName, String flagText) {
        errorIfAny(file, line, CsvRows.trueFalseOrBlankProblem(rowId, flagName, flagText));
    }

    private void errorIfAny(String file, int line, String problem) {
        if (problem != null) {
            error(file, line, problem);
        }
    }

    public void checkDefinitions(JSONArray rows, String file, ModifierScope scope) throws JSONException {
        ItemDataRules rules = rulesFor(scope);
        forEachIdRow(rows, file, "id", (line, definitionId, row, firstUse) -> {
            String otherSource = definitionSourcesById.putIfAbsent(definitionId, file);
            if (firstUse && otherSource != null) {
                error(file, line, "id " + definitionId + " is already used in " + otherSource);
            }
            if (scope == ModifierScope.SECTION_ITEM) {
                checkSection(file, line, definitionId, ModCsv.text(row, "section"));
            }
            if (rules != null) {
                rules.checkDefinitionRow(this, file, line, definitionId, row);
                if (!rules.rollsAffixes()) {
                    return;
                }
            }
            boolean unique = rules != null && rules.definitionsAreUnique() || ModCsv.isTrue(row, "unique");
            String prefixesText = ModCsv.text(row, ItemDefinition.PREFIXES_COLUMN);
            String suffixesText = ModCsv.text(row, ItemDefinition.SUFFIXES_COLUMN);
            String linesText = ModCsv.text(row, ItemDefinition.UNIQUE_LINES_COLUMN);
            List<ModifierRow> pool = new ArrayList<>();
            if (unique) {
                if (!prefixesText.isEmpty() || !suffixesText.isEmpty()) {
                    error(file, line, definitionId + " is unique, so its modifiers belong in " + ItemDefinition.UNIQUE_LINES_COLUMN
                            + ", not in prefixes or suffixes");
                }
                checkPool(file, line, definitionId, linesText, ModifierSlot.UNIQUE, scope, true, pool);
                if (pool.isEmpty()) {
                    error(file, line, definitionId + " is unique but has no " + ItemDefinition.UNIQUE_LINES_COLUMN);
                }
                return;
            }
            if (!linesText.isEmpty()) {
                error(file, line, definitionId + " lists " + ItemDefinition.UNIQUE_LINES_COLUMN + ", but only uniques have them");
            }
            checkPool(file, line, definitionId, prefixesText, ModifierSlot.PREFIX, scope, false, pool);
            checkPool(file, line, definitionId, suffixesText, ModifierSlot.SUFFIX, scope, false, pool);
            if (pool.isEmpty()) {
                error(file, line, definitionId + " has no prefixes or suffixes");
            }
        });
    }

    private void checkSection(String file, int line, String definitionId, String sectionId) {
        HullItemType kind = HullItemType.byIdOrNull(sectionId);
        if (kind == null || !kind.isSection()) {
            error(file, line, definitionId + " has section \"" + sectionId + "\", which is not a ship section");
        }
    }

    public void checkUniqueSources(String file, int line, String definitionId, String sourcesText) {
        try {
            UniqueSource.parseList(sourcesText);
        } catch (IllegalArgumentException e) {
            error(file, line, definitionId + ": " + e.getMessage());
        }
    }

    private void checkPool(String file, int line, String definitionId, String poolText, ModifierSlot slot, ModifierScope scope, boolean unique,
                           List<ModifierRow> pool) {
        for (String entryText : CsvRows.entries(poolText)) {
            if (!ItemModifiers.isReference(entryText)) {
                error(file, line, definitionId + " lists \"" + entryText + "\" inline; reference a modifier as @ID or @ID:weight");
                continue;
            }
            ModifierReference reference = ModifierReference.parse(entryText);
            if (!reference.hasShape(true, true)) {
                error(file, line, definitionId + " entry \"" + entryText + "\" is not @ID, @ID:weight, @ID:tMIN-MAX or @ID:weight:tMIN-MAX");
                continue;
            }
            if (slot == ModifierSlot.UNIQUE && !reference.hasShape(false, false)) {
                error(file, line, definitionId + " line \"" + entryText + "\" has a weight or tier range, but a unique rolls every line");
                continue;
            }
            if (reference.weightText() != null) {
                checkWeight(file, line, definitionId, entryText, reference.weightText());
            }
            if (reference.tierText() != null) {
                checkTierGate(file, line, definitionId, entryText, reference.tierText(), scope);
            }
            ModifierRow modifier = referencedModifier(file, line, definitionId, reference.id(), slot, scope);
            if (modifier == null) {
                continue;
            }
            checkRepeats(file, line, definitionId, modifier, pool);
            pool.add(modifier);
            if (!unique) {
                idsNeedingNames.putIfAbsent(modifier.id(), modifier.line());
            }
        }
    }

    private void checkTierGate(String file, int line, String definitionId, String entryText, String tierText, ModifierScope scope) {
        ItemDataRules rules = rulesFor(scope);
        if (rules != null) {
            rules.checkTierGate(this, file, line, definitionId, entryText, tierText);
        } else {
            error(file, line, definitionId + " entry \"" + entryText + "\" has a tier range, but only star charts have tiers");
        }
    }

    public void checkWeight(String file, int line, String definitionId, String entryText, String weightText) {
        try {
            if (!(Float.parseFloat(weightText.trim()) > 0f)) {
                error(file, line, definitionId + " entry \"" + entryText + "\" needs a weight above zero");
            }
        } catch (NumberFormatException e) {
            error(file, line, definitionId + " entry \"" + entryText + "\" has a weight that is not a number");
        }
    }

    public ModifierRow referencedModifier(String file, int line, String ownerId, String referenceId, ModifierSlot slot, ModifierScope scope) {
        ModifierRow modifier = modifiersById.get(referenceId);
        if (modifier == null) {
            error(file, line, ownerId + " references " + referenceId + ", which is not in " + modifierFileFor(scope));
            return null;
        }
        referencedIds.add(referenceId);
        if (modifier.slot() != null && modifier.slot() != slot) {
            error(file, line, ownerId + " lists " + referenceId + " in its " + slot.id() + " slot, but it is a " + modifier.slot().id());
        }
        if (!modifier.scopes().isEmpty() && !modifier.scopes().contains(scope)) {
            error(file, line, ownerId + " is a " + scope.id() + ", but " + referenceId + " only rolls on "
                    + modifier.scopes().stream().map(ModifierScope::id).collect(Collectors.joining(", ")));
        }
        return modifier;
    }

    private static String modifierFileFor(ModifierScope scope) {
        for (ItemDataRules rules : rules()) {
            if (rules.modifierFile() != null && rules.scope() == scope) {
                return rules.modifierFile();
            }
        }
        return ItemModifiers.dataPath();
    }

    public void checkRepeats(String file, int line, String ownerId, ModifierRow modifier, List<ModifierRow> pool) {
        for (ModifierRow listed : pool) {
            if (listed.id().equals(modifier.id())) {
                error(file, line, ownerId + " lists " + modifier.id() + " more than once");
            } else if (listed.effectNames().size() == 1 && modifier.effectNames().size() == 1
                    && listed.effectNames().get(0).equals(modifier.effectNames().get(0))) {
                error(file, line, ownerId + " lists " + modifier.effectNames().get(0) + " twice, as " + listed.id() + " and " + modifier.id());
            }
        }
    }

    public void checkKindImplicits(JSONArray rows, String file) throws JSONException {
        Map<String, Integer> linesByType = new HashMap<>();
        ModCsv.forEach(rows, (index, row) -> {
            int line = index + FIRST_DATA_LINE;
            String typeId = ModCsv.text(row, "section");
            HullItemType type = HullItemType.byIdOrNull(typeId);
            if (type == null || !type.isSection()) {
                error(file, line, "\"" + typeId + "\" is not a ship section");
            }
            Integer earlierLine = linesByType.putIfAbsent(typeId, line);
            if (earlierLine != null) {
                error(file, line, typeId + " is already listed on line " + earlierLine);
            }
            List<ModifierRow> implicits = new ArrayList<>();
            for (String entryText : CsvRows.entries(ModCsv.text(row, "implicits"))) {
                checkImplicitEntry(file, line, typeId, entryText, implicits, ModifierScope.SECTION_ITEM);
            }
        });
    }

    public void checkCorruptionPool(JSONArray rows, String file, String poolName, ModifierScope scope) throws JSONException {
        List<ModifierRow> baseImplicits = new ArrayList<>();
        Set<String> listedIds = new HashSet<>();
        ModCsv.forEach(rows, (index, row) -> {
            int line = index + FIRST_DATA_LINE;
            int implicitsBefore = baseImplicits.size();
            checkImplicitEntry(file, line, poolName, ModCsv.text(row, CorruptionImplicitPool.IMPLICIT_COLUMN), baseImplicits, scope);
            if (baseImplicits.size() == implicitsBefore) {
                return;
            }
            ModifierRow base = baseImplicits.get(baseImplicits.size() - 1);
            if (!listedIds.add(base.id())) {
                error(file, line, poolName + " lists " + base.id() + " more than once");
            }
            String firstTierText = ModCsv.text(row, CorruptionTier.FIRST_TIER_COLUMN);
            CorruptionTier firstTier = CorruptionTier.byNumberOrNull(firstTierText);
            if (firstTier == null) {
                error(file, line, poolName + " lists \"" + firstTierText + "\" as the first tier of " + base.id() + "; use 1, 2 or 3");
                return;
            }
            for (CorruptionTier tier : CorruptionTier.RAISED) {
                String overrideText = ModCsv.text(row, tier.overrideColumn());
                if (tier.number() <= firstTier.number()) {
                    if (!overrideText.isEmpty()) {
                        error(file, line, poolName + " fills " + tier.overrideColumn() + " for " + base.id() + ", which starts at tier " + firstTier.number()
                                + "; leave it empty");
                    }
                    continue;
                }
                checkCorruptionTier(file, line, poolName, scope, base, tier, overrideText, listedIds);
            }
        });
    }

    private void checkCorruptionTier(String file, int line, String poolName, ModifierScope scope, ModifierRow base, CorruptionTier tier, String overrideText,
                                     Set<String> listedIds) {
        if (overrideText.isEmpty()) {
            String generatedId = tier.generatedId(base.id());
            if (modifiersById.containsKey(generatedId)) {
                error(file, line, poolName + " generates " + generatedId + " for tier " + tier.number() + " of " + base.id()
                        + ", but a modifier row already has that id; rename that row or list it in the " + tier.overrideColumn() + " column");
            }
            return;
        }
        if (!ItemModifiers.isReference(overrideText)) {
            error(file, line, poolName + " lists \"" + overrideText + "\" for tier " + tier.number() + " of " + base.id() + "; reference a modifier as @ID");
            return;
        }
        String overrideId = ModifierReference.parse(overrideText).id();
        ModifierRow override = referencedModifier(file, line, poolName, overrideId, ModifierSlot.IMPLICIT, scope);
        if (override == null) {
            return;
        }
        if (!listedIds.add(override.id())) {
            error(file, line, poolName + " lists " + override.id() + " more than once");
        }
        if (!new HashSet<>(override.effectNames()).containsAll(base.effectNames())) {
            error(file, line, poolName + " uses " + override.id() + " for tier " + tier.number() + " of " + base.id() + ", but it lacks some of "
                    + base.id() + "'s effects");
        }
    }

    public void checkPrototypeImplicits(JSONArray rows, String file, JSONArray hullItemRows, JSONArray kindImplicitRows) throws JSONException {
        Map<String, List<String>> kindImplicitIdsBySection = new HashMap<>();
        ModCsv.forEach(kindImplicitRows, (index, row) -> kindImplicitIdsBySection.put(ModCsv.text(row, "section"),
                CsvRows.entries(ModCsv.text(row, "implicits")).stream().filter(ItemModifiers::isReference)
                        .map(entry -> ModifierReference.parse(entry).id()).toList()));
        Map<String, String> sectionsByBase = new HashMap<>();
        ModCsv.forEach(hullItemRows, (index, row) -> {
            if (!ModCsv.isTrue(row, "unique")) {
                sectionsByBase.put(ModCsv.text(row, "id"), ModCsv.text(row, "section"));
            }
        });
        Map<String, Integer> linesByBase = new HashMap<>();
        Map<String, String> basesByImplicit = new HashMap<>();
        ModCsv.forEach(rows, (index, row) -> {
            int line = index + FIRST_DATA_LINE;
            String baseId = ModCsv.text(row, PrototypeImplicits.BASE_COLUMN);
            String section = sectionsByBase.get(baseId);
            if (section == null) {
                error(file, line, "\"" + baseId + "\" is not a hull item base; prototypes need a non-unique hull item");
                return;
            }
            Integer earlierLine = linesByBase.putIfAbsent(baseId, line);
            if (earlierLine != null) {
                error(file, line, baseId + " is already listed on line " + earlierLine);
            }
            List<ModifierRow> implicits = new ArrayList<>();
            kindImplicitIdsBySection.getOrDefault(section, List.of()).stream().map(modifiersById::get)
                    .filter(Objects::nonNull).forEach(implicits::add);
            int ownCount = implicits.size();
            for (String entryText : CsvRows.entries(ModCsv.text(row, PrototypeImplicits.IMPLICITS_COLUMN))) {
                checkImplicitEntry(file, line, baseId, entryText.trim(), implicits, ModifierScope.SECTION_ITEM);
            }
            if (implicits.size() == ownCount) {
                error(file, line, baseId + " has no prototype implicits");
            }
            for (ModifierRow prototype : implicits.subList(ownCount, implicits.size())) {
                String otherBase = basesByImplicit.putIfAbsent(prototype.id(), baseId);
                if (otherBase != null && !otherBase.equals(baseId)) {
                    error(file, line, prototype.id() + " is already a prototype implicit of " + otherBase);
                }
            }
        });
    }

    public void checkImplicitEntry(String file, int line, String typeId, String entryText, List<ModifierRow> implicits, ModifierScope scope) {
        if (entryText.isEmpty()) {
            return;
        }
        if (!ItemModifiers.isReference(entryText)) {
            error(file, line, typeId + " lists \"" + entryText + "\" inline; reference a modifier as @ID");
            return;
        }
        ModifierReference reference = ModifierReference.parse(entryText);
        if (!reference.hasShape(false, false)) {
            error(file, line, typeId + " entry \"" + entryText + "\" has a weight, but implicits always roll");
            return;
        }
        ModifierRow implicit = referencedModifier(file, line, typeId, reference.id(), ModifierSlot.IMPLICIT, scope);
        if (implicit == null) {
            return;
        }
        for (ModifierRow listed : implicits) {
            if (listed.id().equals(implicit.id())) {
                error(file, line, typeId + " lists " + implicit.id() + " more than once");
            } else if (listed.effectNames().stream().anyMatch(implicit.effectNames()::contains)) {
                error(file, line, typeId + " implicits " + listed.id() + " and " + implicit.id() + " share an effect");
            }
        }
        implicits.add(implicit);
    }

    private void checkNames() {
        idsNeedingNames.forEach((modifierId, line) -> {
            ModifierRow modifier = modifiersById.get(modifierId);
            if (!modifier.named()) {
                error(modifier.file(), line, modifierId + " rolls on items that are not unique, so it needs a name for their common names");
            }
        });
        for (ModifierRow modifier : modifiersById.values()) {
            if (modifier.slot() != null && !modifier.slot().isAffix() && modifier.named()) {
                warning(modifier.file(), modifier.line(), modifier.id() + " is " + (modifier.slot() == ModifierSlot.UNIQUE ? "a unique modifier" : "an implicit")
                        + ", and only prefixes and suffixes show a name");
            }
        }
    }

    public ModifierRow checkReservedModifier(String file, int line, String ownerId, String modifierId, Set<ModifierScope> scopes) {
        ModifierRow modifier = modifiersById.get(modifierId);
        if (modifier == null) {
            error(file, line, ownerId + " reserves " + modifierId + ", which is not in " + ItemModifiers.dataPath());
            return null;
        }
        if (modifier.slot() != null && !modifier.slot().isAffix()) {
            error(file, line, ownerId + " reserves " + modifierId + ", but only a prefix or suffix can be reserved");
        }
        for (ModifierScope scope : scopes) {
            if (!modifier.scopes().isEmpty() && !modifier.scopes().contains(scope)) {
                error(file, line, ownerId + " reserves " + modifierId + " for " + scope.id() + ", but it only rolls on "
                        + modifier.scopes().stream().map(ModifierScope::id).collect(Collectors.joining(", ")));
            }
        }
        Reservation earlier = reservationsById.putIfAbsent(modifierId, new Reservation(ownerId, file, line));
        if (earlier != null) {
            error(file, line, modifierId + " is already reserved by " + earlier.ownerId());
        }
        return modifier;
    }

    private void checkReservations() {
        reservationsById.forEach((modifierId, reservation) -> {
            if (referencedIds.contains(modifierId)) {
                error(reservation.file(), reservation.line(), modifierId + " is reserved by " + reservation.ownerId()
                        + ", so no item pool or implicit may list it");
            }
        });
    }

    private void checkReferences() {
        for (ModifierRow modifier : modifiersById.values()) {
            if (!referencedIds.contains(modifier.id()) && !modifier.scopes().contains(ModifierScope.DOCTRINE)
                    && !reservationsById.containsKey(modifier.id())) {
                warning(modifier.file(), modifier.line(), modifier.id() + " is not used by any item or implicit");
            }
        }
    }
}
