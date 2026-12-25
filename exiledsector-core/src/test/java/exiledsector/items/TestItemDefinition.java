package exiledsector.items;

import exiledsector.items.drop.UniqueSource;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.modifier.Modifier;

import java.util.ArrayList;
import java.util.List;

public final class TestItemDefinition {

    private final String id;
    private HullItemType kind;
    private String name;
    private String icon = ItemDefinition.FALLBACK_ICON;
    private float rarity = 1f;
    private boolean unique;
    private String description = "";
    private final List<PoolEntry> prefixes = new ArrayList<>();
    private final List<PoolEntry> suffixes = new ArrayList<>();
    private final List<PoolEntry> uniqueModifiers = new ArrayList<>();
    private String unlock = "";
    private ItemType type;
    private Enum<?> subtype;
    private final List<UniqueSource> uniqueSources = new ArrayList<>();
    private int socketLimit = ItemDefinition.NO_SOCKET_LIMIT;
    private String mechanic;
    private String volume;
    private String crew;

    private TestItemDefinition(String id) {
        this.id = id;
        this.name = id;
    }

    public static TestItemDefinition definition(String id) {
        return new TestItemDefinition(id);
    }

    public static TestItemDefinition definition(String id, HullItemType kind) {
        return new TestItemDefinition(id).kind(kind);
    }

    public TestItemDefinition kind(HullItemType kind) {
        this.kind = kind;
        return this;
    }

    public TestItemDefinition name(String name) {
        this.name = name;
        return this;
    }

    public TestItemDefinition icon(String icon) {
        this.icon = icon;
        return this;
    }

    public TestItemDefinition rarity(float rarity) {
        this.rarity = rarity;
        return this;
    }

    public TestItemDefinition unique() {
        this.unique = true;
        return this;
    }

    public TestItemDefinition description(String description) {
        this.description = description;
        return this;
    }

    public TestItemDefinition prefixes(Modifier... modifiers) {
        for (Modifier modifier : modifiers) {
            prefixes.add(new PoolEntry(modifier, 1f));
        }
        return this;
    }

    public TestItemDefinition prefixes(PoolEntry... entries) {
        prefixes.addAll(List.of(entries));
        return this;
    }

    public TestItemDefinition prefixes(List<PoolEntry> entries) {
        prefixes.addAll(entries);
        return this;
    }

    public TestItemDefinition suffixes(List<PoolEntry> entries) {
        suffixes.addAll(entries);
        return this;
    }

    public TestItemDefinition suffixes(Modifier... modifiers) {
        for (Modifier modifier : modifiers) {
            suffixes.add(new PoolEntry(modifier, 1f));
        }
        return this;
    }

    public TestItemDefinition suffixes(PoolEntry... entries) {
        suffixes.addAll(List.of(entries));
        return this;
    }

    public TestItemDefinition uniqueModifiers(Modifier... modifiers) {
        for (Modifier modifier : modifiers) {
            uniqueModifiers.add(new PoolEntry(modifier, 1f));
        }
        return this;
    }

    public TestItemDefinition uniqueModifiers(PoolEntry... entries) {
        uniqueModifiers.addAll(List.of(entries));
        return this;
    }

    public TestItemDefinition uniqueModifiers(List<PoolEntry> entries) {
        uniqueModifiers.addAll(entries);
        return this;
    }

    public TestItemDefinition unlock(String unlock) {
        this.unlock = unlock;
        return this;
    }

    public TestItemDefinition type(ItemType type) {
        this.type = type;
        return this;
    }

    public TestItemDefinition subtype(Enum<?> subtype) {
        this.subtype = subtype;
        return this;
    }

    public TestItemDefinition uniqueSources(UniqueSource... sources) {
        uniqueSources.addAll(List.of(sources));
        return this;
    }

    public TestItemDefinition socketLimit(int socketLimit) {
        this.socketLimit = socketLimit;
        return this;
    }

    public TestItemDefinition mechanic(String mechanic) {
        this.mechanic = mechanic;
        return this;
    }

    public TestItemDefinition volume(String volume) {
        this.volume = volume;
        return this;
    }

    public TestItemDefinition crew(String crew) {
        this.crew = crew;
        return this;
    }

    public ItemDefinition build() {
        return new ItemDefinition(id, kind, name, icon, rarity, unique, description, List.copyOf(prefixes), List.copyOf(suffixes),
                List.copyOf(uniqueModifiers), unlock, type, subtype,
                List.copyOf(uniqueSources), socketLimit, mechanic, volume, crew);
    }
}
