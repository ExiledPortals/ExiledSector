package exiledsector.items.modifier;

import exiledsector.ExiledSector;
import exiledsector.TestCsv;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModifierIdAliasesTest {

    private static final Path ALIASES = Path.of("data/config/exiledSector/modifier_id_aliases.csv");
    private static final Path MODIFIERS = Path.of("data/config/exiledSector/item_modifiers.csv");

    private static List<String[]> rows(Path csv) throws IOException {
        List<String> lines = Files.readAllLines(csv, StandardCharsets.UTF_8);
        return lines.subList(1, lines.size()).stream().filter(line -> !line.isBlank()).map(line -> line.split(",", -1)).toList();
    }

    @Test
    void everyShippedAliasRenamesAMissingIdToAModifierThatExists() throws IOException {
        Set<String> modifierIds = rows(MODIFIERS).stream().map(row -> row[0].trim()).collect(Collectors.toSet());
        List<String> problems = new ArrayList<>();
        for (String[] row : rows(ALIASES)) {
            if (modifierIds.contains(row[0].trim())) {
                problems.add(row[0] + " is still a current modifier id");
            }
            if (!modifierIds.contains(row[1].trim())) {
                problems.add(row[1] + " is not a modifier id");
            }
        }

        assertEquals(List.of(), problems);
    }

    @Test
    void anAliasedIdResolvesToItsCurrentId() throws Exception {
        TestCsv.load("alias", ExiledSector.configPath(ModifierIdAliases.DATA_FILE),
                new JSONArray().put(new JSONObject().put("alias", "OLD_MOUNT_MODIFIER").put("id", "NEW_MOUNT_MODIFIER")), ModifierIdAliases::load);

        assertEquals("NEW_MOUNT_MODIFIER", ModifierIdAliases.currentId("OLD_MOUNT_MODIFIER"));
        assertEquals("NEW_MOUNT_MODIFIER", ModifierIdAliases.currentId("NEW_MOUNT_MODIFIER"));
    }
}
