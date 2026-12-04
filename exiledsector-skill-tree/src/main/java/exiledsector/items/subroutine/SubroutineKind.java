package exiledsector.items.subroutine;


import exiledsector.data.EnumKeys;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public enum SubroutineKind {

    MODSPEC_CACHE(false, true, SubroutineKind.UNLIMITED_PER_SHIP, false, false),
    DOCTRINE(false, false, 1, false, true),
    BYPASS(true, true, 1, false, false),
    UNIQUE(false, false, SubroutineKind.UNLIMITED_PER_SHIP, true, true),
    ROOT_CONDUIT(true, false, 1, false, true);

    public static final int UNLIMITED_PER_SHIP = Integer.MAX_VALUE;

    private final boolean bornCorrupted;
    private final boolean rollsNode;
    private final int socketLimitPerShip;
    private final boolean inGenericPools;
    private final boolean uniqueRarity;

    SubroutineKind(boolean bornCorrupted, boolean rollsNode, int socketLimitPerShip, boolean inGenericPools, boolean uniqueRarity) {
        this.bornCorrupted = bornCorrupted;
        this.rollsNode = rollsNode;
        this.socketLimitPerShip = socketLimitPerShip;
        this.inGenericPools = inGenericPools;
        this.uniqueRarity = uniqueRarity;
    }

    public boolean uniqueRarity() {
        return uniqueRarity;
    }

    public boolean inGenericPools() {
        return inGenericPools;
    }

    public static boolean inGenericPools(ItemDefinition definition) {
        SubroutineKind kind = of(definition);
        return kind == null || kind.inGenericPools();
    }

    public String id() {
        return name();
    }

    public boolean bornCorrupted() {
        return bornCorrupted;
    }

    public boolean rollsNode() {
        return rollsNode;
    }

    public int socketLimitPerShip() {
        return socketLimitPerShip;
    }

    public boolean limitsSocketsPerShip() {
        return socketLimitPerShip != UNLIMITED_PER_SHIP;
    }

    public List<ItemDefinition> definitions() {
        List<ItemDefinition> definitions = new ArrayList<>();
        for (ItemDefinition definition : ItemDefinitions.ofType(ItemType.SUBROUTINE)) {
            if (matches(definition)) {
                definitions.add(definition);
            }
        }
        return definitions;
    }

    public static SubroutineKind of(ItemDefinition definition) {
        return definition != null && definition.subtype() instanceof SubroutineKind kind ? kind : null;
    }

    public boolean matches(ItemDefinition definition) {
        return of(definition) == this;
    }

    public boolean matches(Item item) {
        return subroutineOf(item) != null;
    }

    public Subroutine subroutineOf(Item item) {
        return item instanceof Subroutine subroutine && subroutine.subroutineKind() == this ? subroutine : null;
    }

    public static boolean isUnique(ItemDefinition definition) {
        return UNIQUE.matches(definition);
    }

    public static SubroutineKind byIdOrNull(String id) {
        return EnumKeys.parse(SubroutineKind.class, id);
    }

    public static String ids() {
        return Arrays.stream(values()).map(SubroutineKind::id).collect(Collectors.joining(", "));
    }
}
