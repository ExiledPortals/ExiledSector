package exiledsector.items.modifier;

import exiledsector.ExiledSector;
import exiledsector.data.IdAliases;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.Objects;

public final class ModifierIdAliases {

    static final String DATA_FILE = "modifier_id_aliases.csv";
    private static final IdAliases ALIASES = new IdAliases(ExiledSector.configPath(DATA_FILE), "alias", "id",
            Logger.getLogger(ModifierIdAliases.class));

    private ModifierIdAliases() {
    }

    public static String dataPath() {
        return ALIASES.path();
    }

    public static void load() {
        ALIASES.load();
    }

    public static void register(JSONArray rows) throws JSONException {
        ALIASES.register(rows);
    }

    public static void clear() {
        ALIASES.clear();
    }

    public static String currentId(String modifierId) {
        String renamedId = ALIASES.currentId(modifierId);
        return Objects.equals(renamedId, modifierId) ? RolledLine.currentName(modifierId) : renamedId;
    }
}
