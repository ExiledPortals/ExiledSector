package exiledsector.items;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.Seeds;
import exiledsector.data.CsvRows;
import exiledsector.items.drop.UniqueSource;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.ItemRoller;
import exiledsector.items.modifier.ModifierScope;
import exiledsector.items.modifier.ModifierSources;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.modifiers.ModifierEffects;
import exiledsector.modifiers.ModifierLine;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.skills.skilleffect.EffectAliases;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import org.apache.log4j.Logger;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public record ItemDefinition(String id, HullItemType hullItemType, String name, String icon, float rarity, boolean unique,
                                   String description, List<PoolEntry> prefixes, List<PoolEntry> suffixes, List<PoolEntry> uniqueModifiers,
                                   String unlock, ItemType type,
                                   Enum<?> subtype, List<UniqueSource> uniqueSources, int socketLimit, String mechanic,
                                   String volume, String crew) {

    public static final String FALLBACK_ICON = "graphics/icons/cargo/chip1.png";
    public static final int NO_SOCKET_LIMIT = 0;
    public static final String ONE_OF_MECHANIC = "one_of";
    public static final String PREFIXES_COLUMN = "prefixes";
    public static final String SUFFIXES_COLUMN = "suffixes";
    public static final String UNIQUE_LINES_COLUMN = "lines";
    private static final Logger LOG = Logger.getLogger(ItemDefinition.class);

    public ItemDefinition {
        if (hullItemType != null) {
            type = ItemType.HULL_ITEM;
        }
        if (hullItemType != HullItemType.SUBROUTINE) {
            subtype = null;
        }
        uniqueModifiers = uniqueModifiers == null ? List.of() : List.copyOf(uniqueModifiers);
        uniqueSources = uniqueSources == null ? List.of() : List.copyOf(uniqueSources);
        socketLimit = Math.max(NO_SOCKET_LIMIT, socketLimit);
        mechanic = mechanic == null || mechanic.isBlank() ? null : mechanic.trim();
        volume = volume == null || volume.isBlank() ? null : volume.trim();
        crew = crew == null || crew.isBlank() ? null : crew.trim();
    }

    public ItemDefinition(String id, HullItemType hullItemType, String name, String icon, float rarity, boolean unique, String description,
                          List<PoolEntry> prefixes, List<PoolEntry> suffixes, String unlock, ItemType type, Enum<?> subtype,
                          List<UniqueSource> uniqueSources, int socketLimit) {
        this(id, hullItemType, name, icon, rarity, unique, description, prefixes, suffixes, List.of(), unlock, type, subtype, uniqueSources, socketLimit,
                null, null, null);
    }

    public boolean isSectionItem() {
        return hullItemType != null && hullItemType.isSection();
    }

    public boolean keepsOneModifier() {
        return unique && ONE_OF_MECHANIC.equals(mechanic);
    }

    public boolean limitsSocketsPerShip() {
        return socketLimit > NO_SOCKET_LIMIT;
    }

    public ItemDefinition withSocketLimit(int limit) {
        return new ItemDefinition(id, hullItemType, name, icon, rarity, unique, description, prefixes, suffixes, uniqueModifiers, unlock, type, subtype,
                uniqueSources, limit, mechanic, volume, crew);
    }

    public ItemDefinition withMechanic(String itemMechanic) {
        return new ItemDefinition(id, hullItemType, name, icon, rarity, unique, description, prefixes, suffixes, uniqueModifiers, unlock, type, subtype,
                uniqueSources, socketLimit, itemMechanic, volume, crew);
    }

    public ItemDefinition withVolume(String itemArea) {
        return new ItemDefinition(id, hullItemType, name, icon, rarity, unique, description, prefixes, suffixes, uniqueModifiers, unlock, type, subtype,
                uniqueSources, socketLimit, mechanic, itemArea, crew);
    }

    public ItemDefinition withCrew(String itemCrew) {
        return new ItemDefinition(id, hullItemType, name, icon, rarity, unique, description, prefixes, suffixes, uniqueModifiers, unlock, type, subtype,
                uniqueSources, socketLimit, mechanic, volume, itemCrew);
    }

    public static ItemDefinition parseStarChart(JSONObject row) {
        return parseBasics(row, null, ItemType.STAR_CHART, parsePools(row, ModifierScope.STAR_CHART), null, false, "", List.of());
    }

    public static ItemDefinition parseSectionItem(JSONObject row, HullItemType section, List<UniqueSource> uniqueSources) {
        return parseShared(row, section, ItemType.HULL_ITEM, parseItemPools(row, ModifierScope.SECTION_ITEM), null, uniqueSources);
    }

    private static Pools parseItemPools(JSONObject row, ModifierScope scope) {
        String linesText = ModCsv.text(row, UNIQUE_LINES_COLUMN);
        if (!ModCsv.isTrue(row, "unique")) {
            if (!linesText.isEmpty()) {
                throw new IllegalArgumentException("it lists " + UNIQUE_LINES_COLUMN + ", but only uniques have them");
            }
            return parsePools(row, scope);
        }
        if (!ModCsv.text(row, PREFIXES_COLUMN).isEmpty() || !ModCsv.text(row, SUFFIXES_COLUMN).isEmpty()) {
            throw new IllegalArgumentException("it is unique, so its modifiers belong in " + UNIQUE_LINES_COLUMN + ", not in prefixes or suffixes");
        }
        List<PoolEntry> uniqueModifiers = parsePool(definitionId(row), linesText, ModifierSlot.UNIQUE, scope);
        if (uniqueModifiers.isEmpty()) {
            throw new IllegalArgumentException("it is unique but has no " + UNIQUE_LINES_COLUMN);
        }
        rejectRepeats(uniqueModifiers, List.of());
        return Pools.unique(uniqueModifiers);
    }

    private static Pools parsePools(JSONObject row, ModifierScope scope) {
        String definitionId = definitionId(row);
        List<PoolEntry> prefixes = parsePool(definitionId, ModCsv.text(row, PREFIXES_COLUMN), ModifierSlot.PREFIX, scope);
        List<PoolEntry> suffixes = parsePool(definitionId, ModCsv.text(row, SUFFIXES_COLUMN), ModifierSlot.SUFFIX, scope);
        if (prefixes.isEmpty() && suffixes.isEmpty()) {
            throw new IllegalArgumentException("it has no prefixes or suffixes");
        }
        rejectRepeats(prefixes, suffixes);
        return new Pools(prefixes, suffixes);
    }

    public record Pools(List<PoolEntry> prefixes, List<PoolEntry> suffixes, List<PoolEntry> uniqueModifiers) {

        public static final Pools NONE = new Pools(List.of(), List.of());

        public Pools(List<PoolEntry> prefixes, List<PoolEntry> suffixes) {
            this(prefixes, suffixes, List.of());
        }

        public static Pools unique(List<PoolEntry> uniqueModifiers) {
            return new Pools(List.of(), List.of(), uniqueModifiers);
        }
    }

    public static String definitionId(JSONObject row) {
        String definitionId = ModCsv.text(row, "id");
        if (definitionId.isEmpty()) {
            throw new IllegalArgumentException("a row has no id");
        }
        return definitionId;
    }

    public static ItemDefinition parseShared(JSONObject row, HullItemType hullItemType, ItemType itemType, Pools pools, Enum<?> subtype,
                                              List<UniqueSource> uniqueSources) {
        boolean unique = ModCsv.isTrue(row, "unique");
        return parseCommon(row, hullItemType, itemType, pools, subtype, unique, uniqueSources);
    }

    public static ItemDefinition parseCommon(JSONObject row, HullItemType hullItemType, ItemType itemType, Pools pools, Enum<?> subtype,
                                              boolean unique, List<UniqueSource> uniqueSources) {
        return parseBasics(row, hullItemType, itemType, pools, subtype, unique, ModCsv.text(row, "unlock"), uniqueSources);
    }

    private static ItemDefinition parseBasics(JSONObject row, HullItemType hullItemType, ItemType itemType, Pools pools, Enum<?> subtype,
                                              boolean unique, String unlock, List<UniqueSource> uniqueSources) {
        String definitionId = definitionId(row);
        String icon = ModCsv.text(row, "icon");
        float rarity = (float) row.optDouble("rarity", 1.0);
        if (!(rarity >= 0f)) {
            throw new IllegalArgumentException("rarity must be zero or more");
        }
        return new ItemDefinition(definitionId, hullItemType,
                nameOrId(ModCsv.text(row, "name"), definitionId), icon.isEmpty() ? FALLBACK_ICON : icon, rarity, unique,
                ModCsv.text(row, "description"), pools.prefixes(), pools.suffixes(), pools.uniqueModifiers(),
                unlock, itemType, subtype, uniqueSources, NO_SOCKET_LIMIT, null, null, null);
    }

    public boolean hasUniqueRarity() {
        return unique || ItemTypes.uniqueRarity(this);
    }

    public static void rejectRepeats(List<PoolEntry> prefixes, List<PoolEntry> suffixes) {
        List<PoolEntry> combinedPool = new ArrayList<>(prefixes);
        combinedPool.addAll(suffixes);
        for (int index = 0; index < combinedPool.size(); index++) {
            PoolEntry entry = combinedPool.get(index);
            for (PoolEntry laterEntry : combinedPool.subList(index + 1, combinedPool.size())) {
                if (laterEntry.modifier().id().equals(entry.modifier().id())) {
                    throw new IllegalArgumentException(entry.modifier().id() + " is listed more than once");
                }
                if (entry.isSingle() && laterEntry.isSingle() && entry.effectName().equals(laterEntry.effectName())) {
                    throw new IllegalArgumentException(entry.effectName() + " is listed more than once, as "
                            + entry.modifier().id() + " and " + laterEntry.modifier().id());
                }
            }
        }
    }

    public String noun() {
        if (hullItemType != null) {
            return hullItemType.noun();
        }
        return type == null ? Translation.text("socketable.unknown") : Translation.text("socketable.noun." + type.id());
    }

    public List<PoolEntry> pool() {
        List<PoolEntry> combinedPool = new ArrayList<>(prefixes);
        combinedPool.addAll(suffixes);
        combinedPool.addAll(uniqueModifiers);
        return combinedPool;
    }

    public PoolEntry poolEntryFor(String modifierId) {
        for (List<PoolEntry> side : List.of(prefixes, suffixes, uniqueModifiers)) {
            for (PoolEntry entry : side) {
                if (entry.modifier().id().equals(modifierId)) {
                    return entry;
                }
            }
        }
        return null;
    }

    public PoolEntry poolEntryFor(String modifierId, ModifierSlot slot) {
        PoolEntry listedEntry = poolEntryFor(modifierId);
        return listedEntry != null ? listedEntry : singleEntryFor(modifierId, slot);
    }

    private PoolEntry singleEntryFor(String effectName, ModifierSlot slot) {
        for (PoolEntry entry : side(slot)) {
            if (entry.isSingle() && entry.effectName().equals(effectName)) {
                return entry;
            }
        }
        return null;
    }

    public List<RolledModifier> withCurrentIds(List<RolledModifier> modifiers) {
        List<RolledModifier> resolved = null;
        for (int index = 0; index < modifiers.size(); index++) {
            RolledModifier modifier = modifiers.get(index);
            String currentId = currentId(modifier);
            if (!currentId.equals(modifier.modifierId())) {
                if (resolved == null) {
                    resolved = new ArrayList<>(modifiers);
                }
                resolved.set(index, modifier.withModifierId(currentId));
            }
        }
        return resolved == null ? modifiers : resolved;
    }

    public List<RolledModifier> withAddedFixedLines(List<RolledModifier> modifiers) {
        List<RolledModifier> completed = null;
        for (int index = 0; index < modifiers.size(); index++) {
            RolledModifier modifier = modifiers.get(index);
            RolledModifier withAddedLines = withAddedFixedLines(modifier);
            if (withAddedLines != modifier) {
                if (completed == null) {
                    completed = new ArrayList<>(modifiers);
                }
                completed.set(index, withAddedLines);
            }
        }
        return completed == null ? modifiers : completed;
    }

    private RolledModifier withAddedFixedLines(RolledModifier modifier) {
        PoolEntry entry = poolEntryFor(modifier.modifierId());
        if (entry == null || modifier.warped() || modifier.grafted()) {
            return modifier;
        }
        List<RolledLine> lines = null;
        for (ModifierLine line : entry.modifier().lines()) {
            if (!line.canVary() && !modifier.effectNames().contains(line.effectName())) {
                if (lines == null) {
                    lines = new ArrayList<>(modifier.lines());
                }
                lines.add(new RolledLine(line.effectName(), line.roll(new Random(0L))));
            }
        }
        return lines == null ? modifier : modifier.withLines(lines);
    }

    public List<RolledModifier> withCurrentUniquePool(List<RolledModifier> modifiers, long seed) {
        if (keepsOneModifier()) {
            return pool().isEmpty() || modifiers.stream().anyMatch(modifier -> poolEntryFor(modifier.modifierId()) != null)
                    ? inUniqueSlot(modifiers) : ItemRoller.rollKeptModifier(this, seed);
        }
        if (!unique) {
            return modifiers;
        }
        List<RolledModifier> repaired = new ArrayList<>(modifiers.size());
        boolean changed = false;
        for (RolledModifier modifier : modifiers) {
            PoolEntry entry = poolEntryFor(modifier.modifierId());
            if (entry != null) {
                RolledModifier current = withCurrentFixedRolls(modifier, entry).inSlot(ModifierSlot.UNIQUE);
                repaired.add(current);
                changed |= current != modifier;
            } else if (hasUnknownEffect(modifier)) {
                RolledModifier current = modifier.inSlot(ModifierSlot.UNIQUE);
                repaired.add(current);
                changed |= current != modifier;
            } else {
                changed = true;
            }
        }
        for (PoolEntry entry : pool()) {
            String modifierId = entry.modifier().id();
            if (modifiers.stream().noneMatch(modifier -> modifier.modifierId().equals(modifierId))) {
                repaired.add(rollMissing(entry, seed));
                changed = true;
            }
        }
        return changed ? repaired : modifiers;
    }

    private static List<RolledModifier> inUniqueSlot(List<RolledModifier> modifiers) {
        return modifiers.stream().allMatch(modifier -> modifier.slot() == ModifierSlot.UNIQUE) ? modifiers
                : modifiers.stream().map(modifier -> modifier.inSlot(ModifierSlot.UNIQUE)).toList();
    }

    private static boolean isFixed(PoolEntry entry) {
        return entry.modifier().lines().stream().noneMatch(ModifierLine::canVary);
    }

    private static RolledModifier withCurrentFixedRolls(RolledModifier modifier, PoolEntry entry) {
        if (!isFixed(entry)) {
            return modifier;
        }
        List<RolledLine> fixedLines = RolledModifier.roll(entry.modifier(), new Random(0L)).lines();
        return fixedLines.equals(modifier.lines()) ? modifier : modifier.withLines(fixedLines);
    }

    private static RolledModifier rollMissing(PoolEntry entry, long seed) {
        boolean fixed = isFixed(entry);
        Random random = fixed ? new Random(0L) : Seeds.random(seed ^ entry.modifier().id().hashCode());
        return RolledModifier.roll(entry.modifier(), random);
    }

    private boolean hasUnknownEffect(RolledModifier modifier) {
        ModifierEffects effects = ItemEffects.forType(type);
        return modifier.lines().stream().anyMatch(line -> effects.byName(line.effectName()) == null && !EffectAliases.isRetired(line.effectName()));
    }

    private String currentId(RolledModifier modifier) {
        if (modifier.warped() || modifier.grafted() || poolEntryFor(modifier.modifierId()) != null || modifier.lines().size() != 1
                || ModifierSources.isReserved(modifier.modifierId())) {
            return modifier.modifierId();
        }
        PoolEntry entry = singleEntryFor(modifier.lines().get(0).effectName(), unique && modifier.slot() != ModifierSlot.IMPLICIT ? ModifierSlot.UNIQUE : modifier.slot());
        return entry == null ? modifier.modifierId() : entry.modifier().id();
    }

    private List<PoolEntry> side(ModifierSlot slot) {
        return switch (slot) {
            case PREFIX -> prefixes;
            case SUFFIX -> suffixes;
            case UNIQUE -> uniqueModifiers;
            case IMPLICIT -> List.of();
        };
    }

    private static String nameOrId(String name, String id) {
        return name.isEmpty() ? id : name;
    }

    public static List<PoolEntry> parsePool(String definitionId, String poolText, ModifierSlot slot, ModifierScope scope) {
        List<PoolEntry> pool = new ArrayList<>();
        for (String entryText : CsvRows.entries(poolText)) {
            PoolEntry entry = parseEntry(definitionId, entryText, slot, scope);
            if (entry != null) {
                pool.add(entry);
            }
        }
        return List.copyOf(pool);
    }

    private static PoolEntry parseEntry(String definitionId, String entryText, ModifierSlot slot, ModifierScope scope) {
        if (!ItemModifiers.isReference(entryText)) {
            return PoolEntry.parse(entryText, slot, scope);
        }
        try {
            return PoolEntry.parse(entryText, slot, scope);
        } catch (IllegalArgumentException e) {
            LOG.error(ExiledSector.LOG_PREFIX + "Skipping pool entry " + entryText + (definitionId == null ? "" : " of " + definitionId) + ": " + e.getMessage());
            return null;
        }
    }

    public static String currentEffectName(String listedName, ModifierEffects effects) {
        String currentName = effects.currentName(listedName);
        if (currentName == null) {
            LOG.warn(ExiledSector.LOG_PREFIX + "Skipping pool entry " + listedName + ": it is not a skill effect");
        }
        return currentName;
    }

    public String displayName() {
        return Translation.data("socketable." + id + ".name", name);
    }

    public StyledText descriptionText() {
        return description.isEmpty() ? null : Translation.dataStyled("socketable." + id + ".description", description);
    }
}
