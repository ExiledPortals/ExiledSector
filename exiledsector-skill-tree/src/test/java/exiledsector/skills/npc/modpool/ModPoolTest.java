package exiledsector.skills.npc.modpool;

import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModPoolTest {

    private static final int SAMPLED_SEEDS = 60;

    @TempDir
    Path modsFolder;

    @Test
    void superweaponsArsenalIsNeverInThePoolOrAnySample() throws IOException {
        writeMod("Superweapons Arsenal", "superweapons", "Superweapons Arsenal", "");
        writeMod("Renamed Copy", "sw_arsenal_fork", "Super-Weapons Arsenal 2.0", "");
        writeMod("Needs It", "needs_superweapons_data", "Needs The Arsenal", "{\"id\":\"superweapons\"}");
        writeMod("Leans On It", "leans_on_it", "Leans On It", "{\"id\":\"superweapons\"}");
        writeMod("Weapon Pack", "weapon_pack", "Weapon Pack", "");
        writeMod("Faction", "some_faction", "Some Faction", "");
        ModPool pool = ModPool.scan(List.of(modsFolder));
        List<ModProfiles.ModProfile> profiles = new ArrayList<>();
        ModArchetype[] archetypes = ModArchetype.values();
        for (int index = 0; index < pool.mods().size(); index++) {
            profiles.add(profile(pool.mods().get(index), archetypes[index % archetypes.length]));
        }

        assertNull(pool.mod("superweapons"));
        assertNull(pool.mod("sw_arsenal_fork"));
        assertNull(pool.mod("needs_superweapons_data"));
        assertThrows(IllegalArgumentException.class, () -> pool.content(List.of("superweapons")));
        assertTrue(pool.skipped().stream().anyMatch(line -> line.contains("Superweapons Arsenal") && line.contains("never loaded")));
        for (long seed = 1; seed <= SAMPLED_SEEDS; seed++) {
            for (ModSetSampler.ModSet set : ModSetSampler.sample(pool, profiles, seed, 2, 2)) {
                for (String modId : set.modIds()) {
                    assertFalse(ModPool.neverLoaded(modId, pool.mod(modId).name()), set.name() + " holds " + modId);
                    assertFalse("leans_on_it".equals(modId), set.name() + " holds a mod that depends on Superweapons Arsenal");
                }
                assertFalse(set.modIds().isEmpty(), set.name());
            }
        }
    }

    @Test
    void neverLoadedMatchesTheModByIdAndByName() {
        assertTrue(ModPool.neverLoaded("superweapons", null));
        assertTrue(ModPool.neverLoaded("SuperWeapons", "anything"));
        assertTrue(ModPool.neverLoaded("some_id", "Superweapons Arsenal"));
        assertTrue(ModPool.neverLoaded("some_id", "Super Weapons-Arsenal (0.98)"));
        assertFalse(ModPool.neverLoaded("unthemedweapons", "Unthemed Weapons Collection"));
    }

    @Test
    void secondCopiesEmptyModsAndTheModUnderTestAreSkippedAndReported() throws IOException {
        writeMod("Pack 1.0", "pack", "Pack", "");
        writeMod("Pack 1.1", "pack", "Pack", "");
        writeMod("Exiled Sector", "exiledSector", "Exiled Sector", "");
        Path library = modsFolder.resolve("Library");
        Files.createDirectories(library);
        Files.writeString(library.resolve("mod_info.json"), "{\"id\":\"library\",\"name\":\"Library\"}", StandardCharsets.UTF_8);

        ModPool pool = ModPool.scan(List.of(modsFolder, modsFolder.resolve("missing")));

        assertEquals(List.of("pack"), pool.mods().stream().map(ModPool.PoolMod::id).toList());
        assertEquals(modsFolder.resolve("Pack 1.0"), pool.mod("pack").folder());
        assertTrue(pool.skipped().stream().anyMatch(line -> line.contains("older or same copy of pack")));
        assertTrue(pool.skipped().stream().anyMatch(line -> line.contains("the mod under test")));
        assertTrue(pool.skipped().stream().anyMatch(line -> line.contains("Library") && line.contains("no weapons")));
        assertTrue(pool.skipped().stream().anyMatch(line -> line.contains("missing") && line.contains("no such folder")));
    }

    @Test
    void theNewestCopyOfAModIsKeptWhateverItsFolderName() throws IOException {
        writeMod("Lib-1.10.0", "lib", "Lib", "");
        writeMod("Lib-1.9.2", "lib", "Lib", "");
        writeMod("Lib", "lib", "Lib", "");
        Files.writeString(modsFolder.resolve("Lib-1.10.0/mod_info.json"), "{\"id\":\"lib\",\"version\":\"1.10.0\"}", StandardCharsets.UTF_8);
        Files.writeString(modsFolder.resolve("Lib-1.9.2/mod_info.json"), "{\"id\":\"lib\",\"version\":\"1.9.2\"}", StandardCharsets.UTF_8);
        Files.writeString(modsFolder.resolve("Lib/mod_info.json"),
                "{\"id\":\"lib\",\"version\":{\"major\":1,\"minor\":10,\"patch\":\"0b\"}}", StandardCharsets.UTF_8);

        ModPool pool = ModPool.scan(List.of(modsFolder));

        assertEquals(modsFolder.resolve("Lib"), pool.mod("lib").folder());
        assertEquals(2, pool.skipped().stream().filter(line -> line.contains("older or same copy of lib")).count());
        assertTrue(ModPool.compareVersions("0.12.3c", "0.12.3b") > 0);
        assertTrue(ModPool.compareVersions("1.6", "1.6.3") < 0);
        assertEquals(0, ModPool.compareVersions("2.1.0", "2.1.0"));
    }

    @Test
    void aMalformedModInfoIsReadByPatternAndReported() throws IOException {
        Path folder = writeMod("Messy", "messy", "Messy", "");
        Files.writeString(folder.resolve("mod_info.json"), "{\n  \"id\": \"messy\", // the id\n  \"name\": \"Messy Mod\",\n  \"jars\": [,,\n",
                StandardCharsets.UTF_8);

        ModPool pool = ModPool.scan(List.of(modsFolder));

        assertEquals("Messy Mod", pool.mod("messy").name());
        assertTrue(pool.skipped().stream().anyMatch(line -> line.contains("malformed mod_info.json")));
    }

    @Test
    void everySampleCoversEveryArchetypeInThePoolAndPullsInDependencies() throws IOException {
        writeMod("Base", "base", "Base", "");
        List<ModProfiles.ModProfile> profiles = new ArrayList<>();
        for (ModArchetype archetype : ModArchetype.values()) {
            for (int copy = 0; copy < 3; copy++) {
                String id = archetype.name().toLowerCase() + copy;
                writeMod(id, id, id, copy == 0 ? "{\"id\":\"base\"}" : "");
            }
        }
        ModPool pool = ModPool.scan(List.of(modsFolder));
        for (ModPool.PoolMod mod : pool.mods()) {
            ModArchetype archetype = mod.id().equals("base") ? null : ModArchetype.valueOf(mod.id().substring(0, mod.id().length() - 1).toUpperCase());
            profiles.add(profile(mod, archetype));
        }

        for (long seed = 1; seed <= SAMPLED_SEEDS; seed++) {
            List<ModSetSampler.ModSet> sets = ModSetSampler.sample(pool, profiles, seed, 1, 1);
            for (ModSetSampler.ModSet set : sets) {
                assertEquals(EnumSet.allOf(ModArchetype.class), EnumSet.copyOf(set.archetypes()), set.name());
                boolean needsBase = set.modIds().stream().anyMatch(modId -> modId.endsWith("0"));
                assertEquals(needsBase, set.modIds().contains("base"), set.name() + " " + set.modIds());
            }
            assertTrue(sets.get(0).mods().size() < sets.get(1).mods().size(), "small against large at seed " + seed);
            assertEquals(sets.stream().map(ModSetSampler.ModSet::modIds).toList(),
                    ModSetSampler.sample(pool, profiles, seed, 1, 1).stream().map(ModSetSampler.ModSet::modIds).toList());
        }
    }

    @Test
    void archetypesComeFromTheModsOwnNumbers() {
        ModPool.PoolMod mod = new ModPool.PoolMod("mod", "Mod", "1.0", modsFolder, List.of());

        assertEquals(Set.of(ModArchetype.WEAPON_PACK), ModProfiles.archetypesOf(numbers(mod, 40, 2, 5, 0, Set.of(), 0.1f)));
        assertEquals(Set.of(ModArchetype.HULL_PACK), ModProfiles.archetypesOf(numbers(mod, 12, 0, 30, 2, Set.of(), 0.1f)));
        assertEquals(Set.of(ModArchetype.VANILLA_LIKE_FACTION), ModProfiles.archetypesOf(numbers(mod, 40, 2, 30, 2, Set.of("faction"), 0.1f)));
        assertEquals(Set.of(ModArchetype.FAR_FROM_VANILLA_FACTION, ModArchetype.SCRIPT_HEAVY),
                ModProfiles.archetypesOf(numbers(mod, 40, 30, 30, 20, Set.of("faction"), ModProfiles.FAR_FROM_VANILLA_DISTANCE)));
        assertEquals(Set.of(), ModProfiles.archetypesOf(numbers(mod, 3, 3, 2, 0, Set.of(), 0.9f)));
    }

    @Test
    void modRowsReplaceVanillaRowsByIdAndFactionFilesMerge() throws IOException {
        Path base = modsFolder.resolve("base/data");
        Path mod = modsFolder.resolve("mod/data");
        write(base.resolve("weapons/weapon_data.csv"), "name,id,range\nGun,gun,500\nLaser,laser,700\n");
        write(mod.resolve("weapons/weapon_data.csv"), "id,range,extra\n#comment,,\ngun,900,yes\nnew_gun,400,\n");
        write(base.resolve("world/factions/hegemony.faction"),
                "{\"id\":\"hegemony\", # the id\n \"knownWeapons\":{\"tags\":[\"base_bp\"],\"weapons\":[\"gun\"]}}");
        write(mod.resolve("world/factions/hegemony.faction"), "{\"knownWeapons\":{\"tags\":[\"mod_bp\"]},\"color\":[1,2,3]}");
        write(mod.resolve("world/factions/broken.faction"), "{\"id\": [[[");
        write(mod.resolve("world/factions/other_mods_faction.faction"), "{\"knownWeapons\":{\"tags\":[\"mod_bp\"]}}");
        write(mod.resolve("hulls/ship_data.csv"), "name,designation\nNo Id,Frigate\n");
        GameContent content = GameContent.of(List.of(new GameContent.Source("base", base), new GameContent.Source("mod", mod)));

        List<Map<String, String>> rows = content.csvRows("weapons/weapon_data.csv");
        List<JSONObject> factions = content.mergedJson("world/factions", ".faction");

        assertEquals(List.of("gun", "laser", "new_gun"), rows.stream().map(row -> row.get("id")).toList());
        assertEquals("900", rows.get(0).get("range"));
        assertEquals("mod", GameContent.sourceOf(rows.get(0)));
        assertEquals("base", GameContent.sourceOf(rows.get(1)));
        assertEquals(2, factions.size());
        assertEquals(List.of("hegemony"), content.factions().stream().map(faction -> faction.optString("id")).toList());
        assertTrue(content.skipped().stream().anyMatch(line -> line.startsWith("mod: other_mods_faction.faction (no faction id")),
                content.skipped().toString());
        assertEquals("hegemony", factions.get(0).optString("id"));
        assertEquals("[\"base_bp\",\"mod_bp\"]", factions.get(0).optJSONObject("knownWeapons").optJSONArray("tags").toString());
        assertEquals(mod.resolve("weapons/weapon_data.csv"), content.file("weapons/weapon_data.csv"));
        assertNull(content.file("weapons/missing.wpn"));
        assertTrue(content.csvRows("hulls/ship_data.csv").isEmpty());
        assertTrue(content.skipped().stream().anyMatch(line -> line.startsWith("mod: broken.faction")), content.skipped().toString());
        assertTrue(content.skipped().stream().anyMatch(line -> line.contains("no id column")), content.skipped().toString());
    }

    private static ModProfiles.ModProfile profile(ModPool.PoolMod mod, ModArchetype archetype) {
        return new ModProfiles.ModProfile(mod, 0, 0, 0, 0, 0, Set.of(), 0f, archetype == null ? Set.of() : Set.of(archetype), List.of());
    }

    private static ModProfiles.ModProfile numbers(ModPool.PoolMod mod, int weapons, int scriptedWeapons, int hulls, int hullsWithOwnSystem,
                                                  Set<String> ownFactionIds, float distance) {
        return new ModProfiles.ModProfile(mod, weapons, scriptedWeapons, hulls, hullsWithOwnSystem, 0, ownFactionIds, distance, Set.of(), List.of());
    }

    private Path writeMod(String folderName, String id, String name, String dependency) throws IOException {
        Path folder = modsFolder.resolve(folderName);
        write(folder.resolve("mod_info.json"), "{\n  \"id\": \"" + id + "\", # comment\n  \"name\": \"" + name + "\",\n  \"dependencies\": ["
                + dependency + "]\n}\n");
        write(folder.resolve("data/weapons/weapon_data.csv"), "name,id\n");
        return folder;
    }

    private static void write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }
}
