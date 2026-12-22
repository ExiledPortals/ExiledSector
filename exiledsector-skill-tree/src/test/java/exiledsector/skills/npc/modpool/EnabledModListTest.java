package exiledsector.skills.npc.modpool;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EnabledModListTest {

    @TempDir
    Path modFolder;

    @Test
    void loadsTheEnabledModsWithTheirDependenciesAndReportsWhatItSkipsOrCannotFind() throws Exception {
        writeMod("Weapon Pack", "weapon_pack", "Weapon Pack", "", true);
        writeMod("Faction", "some_faction", "Some Faction", "{\"id\":\"ship_library\"},{\"id\":\"lazylib\"}", true);
        writeMod("Ship Library", "ship_library", "Ship Library", "", true);
        writeMod("LazyLib", "lazylib", "LazyLib", "", false);
        writeMod("Superweapons Arsenal", "superweapons", "Superweapons Arsenal", "", true);
        writeMod("Arsenal Addon", "arsenal_addon", "Arsenal Addon", "{\"id\":\"superweapons\"}", true);
        writeMod("Exiled Sector", "exiledSector", "Exiled Sector", "", true);
        writeMod("Disabled", "disabled_mod", "Disabled", "", true);
        write(modFolder.resolve(EnabledModList.ENABLED_MODS_FILE), "{\n  # comment\n  \"enabledMods\": [\"weapon_pack\", \"some_faction\", \"lazylib\","
                + " \"superweapons\", \"arsenal_addon\", \"exiledSector\", \"uninstalled_mod\", \"weapon_pack\"]\n}\n");

        EnabledModList modList = EnabledModList.read(modFolder);

        assertEquals(List.of("ship_library", "some_faction", "weapon_pack"), modList.mods().stream().map(ModPool.PoolMod::id).toList());
        assertEquals(List.of("ship_library"), modList.addedDependencyIds());
        assertEquals(List.of("uninstalled_mod"), modList.missingIds());
        assertEquals(List.of(new EnabledModList.Skip("lazylib", ModPool.NO_CONTENT_REASON),
                new EnabledModList.Skip("superweapons", ModPool.NEVER_LOADED_REASON),
                new EnabledModList.Skip("arsenal_addon", EnabledModList.NEEDS_NEVER_LOADED_REASON),
                new EnabledModList.Skip("exiledSector", ModPool.MOD_UNDER_TEST_REASON)), modList.skips());
        assertEquals(List.of("ship_library", "some_faction", "weapon_pack"), modList.content().modIds());
        assertEquals(modFolder.resolve("Weapon Pack/data"), modList.content().sources().get(3).dataFolder());
    }

    @Test
    void superweaponsArsenalStaysOutUnderAnyIdEvenWhenAnotherModNeedsIt() throws Exception {
        writeMod("Renamed Arsenal", "sw_fork", "Super-Weapons Arsenal 2.0", "", true);
        writeMod("Needs Fork", "needs_fork", "Needs Fork", "{\"id\":\"sw_fork\"}", true);
        write(modFolder.resolve(EnabledModList.ENABLED_MODS_FILE), "{\"enabledMods\": [\"needs_fork\", \"sw_fork\", \"superweaponsarsenal\"]}");

        EnabledModList modList = EnabledModList.read(modFolder);

        assertEquals(List.of(), modList.mods());
        assertEquals(List.of(new EnabledModList.Skip("needs_fork", EnabledModList.NEEDS_NEVER_LOADED_REASON),
                new EnabledModList.Skip("sw_fork", ModPool.NEVER_LOADED_REASON),
                new EnabledModList.Skip("superweaponsarsenal", ModPool.NEVER_LOADED_REASON)), modList.skips());
        assertEquals(List.of(), modList.missingIds());
    }

    @Test
    void aModFolderWithoutAnEnabledListCannotBeRead() {
        assertThrows(NoSuchFileException.class, () -> EnabledModList.read(modFolder));
    }

    private void writeMod(String folderName, String id, String name, String dependencies, boolean withContent) throws IOException {
        Path folder = modFolder.resolve(folderName);
        write(folder.resolve("mod_info.json"), "{\n  \"id\": \"" + id + "\",\n  \"name\": \"" + name + "\",\n  \"dependencies\": [" + dependencies + "]\n}\n");
        if (withContent) {
            write(folder.resolve("data/weapons/weapon_data.csv"), "name,id\n");
        }
    }

    private static void write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }
}
