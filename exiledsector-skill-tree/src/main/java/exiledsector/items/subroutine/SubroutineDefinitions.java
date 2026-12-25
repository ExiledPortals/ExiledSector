package exiledsector.items.subroutine;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.items.ItemDefinition;
import exiledsector.items.HullItemType;
import exiledsector.items.ItemType;
import exiledsector.items.ItemVolumes;
import exiledsector.items.drop.UniqueSource;
import exiledsector.items.modifier.ModifierScope;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.modifier.ModifierSlot;
import org.json.JSONObject;

import java.util.List;
import java.util.regex.Pattern;

public final class SubroutineDefinitions {

    static final String DATA_FILE = "subroutines.csv";
    public static final String SUBROUTINE_KIND_COLUMN = "kind";
    public static final String DOCTRINE_ARCHIVE_KIND = "DOCTRINE";
    public static final String UNIQUE_LINES_COLUMN = ItemDefinition.UNIQUE_LINES_COLUMN;
    public static final String UNIQUE_SOURCE_COLUMN = "source";
    public static final String SOCKET_LIMIT_COLUMN = "socket_limit";
    public static final String MECHANIC_COLUMN = "mechanic";
    private static final Pattern WHOLE_NUMBER = Pattern.compile("\\d{1,9}");

    private SubroutineDefinitions() {
    }

    public static String dataPath() {
        return ExiledSector.configPath(DATA_FILE);
    }

    public static boolean isDoctrineArchiveRow(JSONObject row) {
        return DOCTRINE_ARCHIVE_KIND.equalsIgnoreCase(ModCsv.text(row, SUBROUTINE_KIND_COLUMN).trim());
    }

    public static String kindIds() {
        return SubroutineKind.ids() + ", " + DOCTRINE_ARCHIVE_KIND;
    }

    static ItemDefinition parse(JSONObject row) {
        String definitionId = ItemDefinition.definitionId(row);
        String kindText = ModCsv.text(row, SUBROUTINE_KIND_COLUMN);
        SubroutineKind subroutineKind = SubroutineKind.byIdOrNull(kindText);
        boolean doctrineArchive = isDoctrineArchiveRow(row);
        if (subroutineKind == null && !doctrineArchive) {
            throw new IllegalArgumentException(definitionId + " has kind \"" + kindText + "\"; expected one of " + kindIds());
        }
        String linesText = ModCsv.text(row, UNIQUE_LINES_COLUMN);
        List<PoolEntry> uniqueLines = List.of();
        if (subroutineKind == SubroutineKind.UNIQUE) {
            if (!ModCsv.isTrue(row, "unique")) {
                throw new IllegalArgumentException(definitionId + " is a " + SubroutineKind.UNIQUE.id() + " subroutine, so unique must be true");
            }
            uniqueLines = ItemDefinition.parsePool(definitionId, linesText, ModifierSlot.UNIQUE, ModifierScope.UNIQUE_SUBROUTINE);
            ItemDefinition.rejectRepeats(uniqueLines, List.of());
        } else if (!linesText.isEmpty()) {
            throw new IllegalArgumentException(definitionId + " lists lines, but only " + SubroutineKind.UNIQUE.id() + " subroutines have them");
        }
        String mechanic = ModCsv.text(row, MECHANIC_COLUMN);
        String mechanicProblem = mechanicProblem(definitionId, subroutineKind, mechanic);
        if (mechanicProblem != null) {
            throw new IllegalArgumentException(mechanicProblem);
        }
        List<UniqueSource> sources = UniqueSource.parseList(row.optString(UNIQUE_SOURCE_COLUMN, ""));
        String socketLimitText = row.optString(SOCKET_LIMIT_COLUMN, "");
        Integer socketLimit = parsedSocketLimit(socketLimitText);
        if (socketLimit == null) {
            throw new IllegalArgumentException(definitionId + " has socket limit \"" + socketLimitText.trim()
                    + "\"; expected a whole number of 0 or more, or blank for no limit");
        }
        HullItemType hullItemType = doctrineArchive ? HullItemType.DOCTRINE_ARCHIVE : HullItemType.SUBROUTINE;
        return ItemDefinition.parseShared(row, hullItemType, ItemType.HULL_ITEM, ItemDefinition.Pools.unique(uniqueLines),
                subroutineKind, sources).withSocketLimit(socketLimit).withMechanic(mechanic).withVolume(row.optString(ItemVolumes.VOLUME_COLUMN, ""));
    }

    static String mechanicProblem(String definitionId, SubroutineKind subroutineKind, String mechanic) {
        if (mechanic.isEmpty() || (subroutineKind == SubroutineKind.UNIQUE && ItemDefinition.ONE_OF_MECHANIC.equals(mechanic))) {
            return null;
        }
        return definitionId + " has mechanic \"" + mechanic + "\"; only " + SubroutineKind.UNIQUE.id() + " subroutines have one, and it must be "
                + ItemDefinition.ONE_OF_MECHANIC;
    }

    static Integer parsedSocketLimit(String socketLimitText) {
        String trimmed = socketLimitText == null ? "" : socketLimitText.trim();
        if (trimmed.isEmpty()) {
            return ItemDefinition.NO_SOCKET_LIMIT;
        }
        return WHOLE_NUMBER.matcher(trimmed).matches() ? Integer.valueOf(trimmed) : null;
    }
}
