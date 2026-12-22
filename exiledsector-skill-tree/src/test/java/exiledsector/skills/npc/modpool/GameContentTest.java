package exiledsector.skills.npc.modpool;

import exiledsector.skills.npc.weapon.VanillaWeaponData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameContentTest {

    @TempDir
    Path installFolder;

    @Test
    void theChosenVanillaDataFolderFeedsVanillaAndModdedContentAndTheAvailabilityCheck() throws IOException {
        Path dataFolder = installFolder.resolve("starsector-core/data");
        Path modDataFolder = installFolder.resolve("mods/Some Mod/data");
        Path defaultDataFolder = GameContent.vanillaDataFolder();
        GameContent contentBefore = GameContent.current();
        try {
            GameContent.useVanillaDataFolder(dataFolder);

            assertEquals(List.of(new GameContent.Source(GameContent.VANILLA_SOURCE_ID, dataFolder)), GameContent.current().sources());
            assertEquals(dataFolder, GameContent.withMods(List.of(new GameContent.Source("some_mod", modDataFolder))).sources().get(0).dataFolder());
            assertFalse(VanillaWeaponData.available());

            write(dataFolder.resolve(VanillaWeaponData.WEAPON_DATA_PATH), "name,id\nChosen Gun,chosen_gun\n");
            write(dataFolder.resolve(VanillaWeaponData.WING_DATA_PATH), "id,variant\n");
            Files.createDirectories(dataFolder.resolve(VanillaWeaponData.VARIANTS_PATH));

            assertTrue(VanillaWeaponData.available());
            List<Map<String, String>> weaponRows = GameContent.current().csvRows(VanillaWeaponData.WEAPON_DATA_PATH);
            assertEquals(List.of("chosen_gun"), weaponRows.stream().map(row -> row.get("id")).toList());
        } finally {
            GameContent.useVanillaDataFolder(defaultDataFolder);
            GameContent.use(contentBefore);
        }
    }

    private static void write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }
}
