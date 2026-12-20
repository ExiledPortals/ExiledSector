package exiledsector.loot;

import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.items.ItemDefinition;
import exiledsector.items.HullItemType;
import exiledsector.items.ItemUnlock;
import exiledsector.items.crafting.material.CraftingInhibitor;
import exiledsector.items.drop.DroppableDefinitions;

import java.util.ArrayList;
import java.util.List;

public enum DropType {
    ITEM(null),
    HULL_ITEM(ITEM),
    BRIDGE(HULL_ITEM, HullItemType.BRIDGE),
    CREW_QUARTERS(HULL_ITEM, HullItemType.CREW_QUARTERS),
    ENGINE_ROOM(HULL_ITEM, HullItemType.ENGINE_ROOM),
    REACTOR(HULL_ITEM, HullItemType.REACTOR),
    ARMOR_PLATING(HULL_ITEM, HullItemType.ARMOR_PLATING),
    WEAPON_MOUNT(HULL_ITEM, HullItemType.WEAPON_MOUNT),
    SHIELD_GENERATOR(HULL_ITEM, HullItemType.SHIELD_GENERATOR),
    PHASE_COIL(HULL_ITEM, HullItemType.PHASE_COIL),
    FLIGHT_DECK(HULL_ITEM, HullItemType.FLIGHT_DECK),
    SUBROUTINE(HULL_ITEM, HullItemType.SUBROUTINE),
    DOCTRINE_ARCHIVE(HULL_ITEM, HullItemType.DOCTRINE_ARCHIVE),
    STAR_CHART(ITEM),
    SCHEMATIC(ITEM),
    CRAFTING_ITEM(ITEM),
    BASIC_CRAFTING_ITEM(CRAFTING_ITEM),
    ENGRAM(CRAFTING_ITEM),
    INHIBITOR(CRAFTING_ITEM),
    FEEDSTOCK(ITEM),
    CATALYST(ITEM),
    UNLOCKED_WEAPON(ITEM),
    UNLOCKED_LPC(ITEM),
    WEAPON(ITEM),
    RESOURCE(ITEM),
    BLUEPRINT(ITEM),
    AI_CORE(ITEM),
    COLONY_ITEM(ITEM);

    private final DropType parent;
    private final HullItemType hullItemType;
    private final List<DropType> chain;

    DropType(DropType parent) {
        this(parent, null);
    }

    DropType(DropType parent, HullItemType hullItemType) {
        this.parent = parent;
        this.hullItemType = hullItemType;
        List<DropType> selfToRoot = new ArrayList<>();
        selfToRoot.add(this);
        for (DropType ancestor = parent; ancestor != null; ancestor = ancestor.parent) {
            selfToRoot.add(ancestor);
        }
        this.chain = List.copyOf(selfToRoot);
    }

    public static DropType forHullItemType(HullItemType hullItemType) {
        for (DropType type : values()) {
            if (hullItemType != null && type.hullItemType == hullItemType) {
                return type;
            }
        }
        return null;
    }

    public static DropType forDefinition(ItemDefinition definition) {
        DropType type = forHullItemType(definition.hullItemType());
        return type != null ? type : ITEM;
    }

    public static DropType forCraftingItem(String itemId) {
        return CraftingInhibitor.byItemId(itemId) != null ? INHIBITOR : BASIC_CRAFTING_ITEM;
    }

    public DropType parent() {
        return parent;
    }

    public List<DropType> chain() {
        return chain;
    }

    public HullItemType hullItemType() {
        return hullItemType;
    }

    public boolean dropsHullItems() {
        return hullItemType != null;
    }

    public boolean coversHullItems() {
        return chain.contains(HULL_ITEM);
    }

    public boolean isVanilla() {
        return this == WEAPON || this == RESOURCE || this == BLUEPRINT || this == AI_CORE;
    }

    public boolean canDrop(SectorAPI sector) {
        if (sector == null) {
            return true;
        }
        if (coversHullItems() && !ItemUnlock.hullItemsAvailable(sector)) {
            return false;
        }
        if (hullItemType == null) {
            return true;
        }
        return hullItemType.isSection() ? DroppableDefinitions.hasDroppableBasic(hullItemType) : DroppableDefinitions.hasDroppable(hullItemType);
    }
}
