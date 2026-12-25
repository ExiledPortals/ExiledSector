package exiledsector.items;

import exiledsector.data.EnumKeys;
import exiledsector.i18n.Translation;
import exiledsector.items.modifier.ItemImplicits;
import exiledsector.items.modifier.Modifier;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public enum HullItemType {

    SUBROUTINE("subroutine", HullItemType.UNLIMITED_PER_SHIP, null),
    DOCTRINE_ARCHIVE("doctrine_archive", 1, null),
    BRIDGE("bridge", 1, null),
    CREW_QUARTERS("crew_quarters", 1, "req_crewed"),
    ENGINE_ROOM("engine_room", 1, null),
    REACTOR("reactor", 1, null),
    ARMOR_PLATING("armor_plating", 1, null),
    WEAPON_MOUNT("weapon_mount", 1, null),
    SHIELD_GENERATOR("shield_generator", 1, "req_shields"),
    PHASE_COIL("phase_coil", 1, "req_phase"),
    FLIGHT_DECK("flight_deck", 1, "req_strikecraft_bays");

    public static final int UNLIMITED_PER_SHIP = Integer.MAX_VALUE;
    private static final List<HullItemType> SECTIONS = Arrays.stream(values()).filter(HullItemType::isSection).toList();
    private static final List<HullItemType> NON_SECTIONS = Arrays.stream(values()).filter(type -> !type.isSection()).toList();

    private final String id;
    private final int socketLimitPerShip;
    private final String requirementTag;

    HullItemType(String id, int socketLimitPerShip, String requirementTag) {
        this.id = id;
        this.socketLimitPerShip = socketLimitPerShip;
        this.requirementTag = requirementTag;
    }

    public static HullItemType byId(String id) {
        HullItemType type = byIdOrNull(id);
        if (type == null) {
            throw new IllegalArgumentException("Unknown hull item type \"" + id + "\"; expected one of "
                    + Arrays.stream(values()).map(HullItemType::id).collect(Collectors.joining(", ")));
        }
        return type;
    }

    public static HullItemType byIdOrNull(String id) {
        return EnumKeys.byId(values(), HullItemType::id, id);
    }

    public static List<HullItemType> sections() {
        return SECTIONS;
    }

    public static List<HullItemType> nonSections() {
        return NON_SECTIONS;
    }

    public String id() {
        return id;
    }

    public boolean isSection() {
        return this != SUBROUTINE && this != DOCTRINE_ARCHIVE;
    }

    public int socketLimitPerShip() {
        return socketLimitPerShip;
    }

    public boolean limitsSocketsPerShip() {
        return socketLimitPerShip != UNLIMITED_PER_SHIP;
    }

    public String requirementTag() {
        return requirementTag;
    }

    public List<Modifier> implicits() {
        return ItemImplicits.forType(this);
    }

    public String displayName() {
        return Translation.text("section.type." + id);
    }

    public String pluralName() {
        return Translation.text("section.plural." + id);
    }

    public String noun() {
        return Translation.text("socketable.noun." + id);
    }
}
