package exiledsector.items.modifier;

import exiledsector.ExiledSector;
import exiledsector.data.IdAliases;
import org.apache.log4j.Logger;

import java.util.Objects;

public final class ModifierIdAliases {

    static final String DATA_FILE = "modifier_id_aliases.csv";
    private static final IdAliases ALIASES = new IdAliases(ExiledSector.configPath(DATA_FILE), "alias", "id",
            Logger.getLogger(ModifierIdAliases.class));

    private ModifierIdAliases() {
    }

    public static void load() {
        ALIASES.load();
    }

    public static String currentId(String modifierId) {
        String renamedId = ALIASES.currentId(modifierId);
        return Objects.equals(renamedId, modifierId) ? RolledLine.currentName(modifierId) : renamedId;
    }
}
