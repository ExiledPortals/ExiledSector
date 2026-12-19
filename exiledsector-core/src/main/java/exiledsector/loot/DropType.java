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
    SUBROUTINE(ITEM, HullItemType.SUBROUTINE, HullItemType.DOCTRINE_ARCHIVE),
    STAR_CHART(ITEM),
    SCHEMATIC(ITEM),
    CRAFTING_ITEM(ITEM),
    BASIC_CRAFTING_ITEM(CRAFTING_ITEM),
    ENGRAM(CRAFTING_ITEM),
    INHIBITOR(CRAFTING_ITEM),
    FEEDSTOCK(ITEM),
    CATALYST(ITEM),
    WEAPON(ITEM),
    RESOURCE(ITEM),
    BLUEPRINT(ITEM),
    AI_CORE(ITEM),
    COLONY_ITEM(ITEM);

    private final DropType parent;
    private final List<HullItemType> hullItemTypes;
    private final List<DropType> chain;

    DropType(DropType parent, HullItemType... hullItemTypes) {
        this.parent = parent;
        this.hullItemTypes = List.of(hullItemTypes);
        List<DropType> selfToRoot = new ArrayList<>();
        selfToRoot.add(this);
        for (DropType ancestor = parent; ancestor != null; ancestor = ancestor.parent) {
            selfToRoot.add(ancestor);
        }
        this.chain = List.copyOf(selfToRoot);
    }

    public static DropType forHullItemType(HullItemType hullItemType) {
        for (DropType type : values()) {
            if (hullItemType != null && type.hullItemTypes.contains(hullItemType)) {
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

    public boolean dropsHullItems() {
        return !hullItemTypes.isEmpty();
    }

    public boolean isVanilla() {
        return this == WEAPON || this == RESOURCE || this == BLUEPRINT || this == AI_CORE;
    }

    public boolean isSection() {
        return hullItemTypes.size() == 1 && hullItemTypes.get(0).isSection();
    }

    public boolean canDrop(SectorAPI sector) {
        if (sector == null) {
            return true;
        }
        if ((this == HULL_ITEM || isSection()) && !ItemUnlock.sectionItemsAvailable(sector)) {
            return false;
        }
        if (hullItemTypes.isEmpty()) {
            return true;
        }
        return this == SUBROUTINE ? hullItemTypes.stream().anyMatch(DroppableDefinitions::hasDroppable)
                : DroppableDefinitions.hasDroppableBasic(hullItemTypes.get(0));
    }
}
