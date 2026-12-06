package exiledsector.items.modifier;

import exiledsector.ExiledSector;
import exiledsector.TestCsv;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModifierIdAliasesTest {

    private static final Path ALIASES = Path.of("data/config/exiledSector/modifier_id_aliases.csv");
    private static final Path MODIFIERS = Path.of("data/config/exiledSector/item_modifiers.csv");

    @Test
    void anAliasedIdResolvesToItsCurrentId() throws Exception {
        TestCsv.load("alias", ExiledSector.configPath(ModifierIdAliases.DATA_FILE),
                new JSONArray().put(new JSONObject().put("alias", "OLD_MOUNT_MODIFIER").put("id", "NEW_MOUNT_MODIFIER")), ModifierIdAliases::load);

        assertEquals("NEW_MOUNT_MODIFIER", ModifierIdAliases.currentId("OLD_MOUNT_MODIFIER"));
        assertEquals("NEW_MOUNT_MODIFIER", ModifierIdAliases.currentId("NEW_MOUNT_MODIFIER"));
    }
}
