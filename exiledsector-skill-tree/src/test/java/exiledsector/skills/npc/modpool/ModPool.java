package exiledsector.skills.npc.modpool;

import exiledsector.skills.npc.weapon.VanillaWeaponData;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class ModPool {

    public static final List<Path> MOD_FOLDERS = List.of(Path.of("C:/Games/Starsector-0.98.5a-RC9/mods"), Path.of("E:/Dev/other mods"));
    public static final String MODS_PROPERTY = "exiledsector.paperMods";
    static final Set<String> NEVER_LOADED_MOD_IDS = Set.of("superweapons", "superweaponsarsenal", "superweapons_arsenal");
    static final String NEVER_LOADED_NAME_MARKER = "superweapon";
    static final Set<String> MOD_UNDER_TEST_IDS = Set.of("exiledsector");
    static final String NEVER_LOADED_REASON = "never loaded (Superweapons Arsenal)";
    static final String MOD_UNDER_TEST_REASON = "the mod under test";
    static final String NO_CONTENT_REASON = "no weapons, hulls, hull mods or factions";
    private static final String MOD_INFO_FILE = "mod_info.json";
    private static final String DATA_FOLDER = "data";
    private static final List<String> CONTENT_FILES = List.of(VanillaWeaponData.WEAPON_DATA_PATH, "hulls/ship_data.csv", "hullmods/hull_mods.csv");
    private static final Pattern ID_FIELD = Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern VERSION_PART = Pattern.compile("[0-9]+|[A-Za-z]+");
    private static final Pattern NAME_FIELD = Pattern.compile("\"name\"\\s*:\\s*\"([^\"]+)\"");

    public record PoolMod(String id, String name, String version, Path folder, List<String> dependencyIds) {

        public Path dataFolder() {
            return folder.resolve(DATA_FOLDER);
        }

        public GameContent.Source source() {
            return new GameContent.Source(id, dataFolder());
        }
    }

    private final Map<String, PoolMod> modsById;
    private final List<String> skipped;
    private final Map<String, String> exclusionsById;

    private ModPool(Map<String, PoolMod> modsById, List<String> skipped, Map<String, String> exclusionsById) {
        this.modsById = modsById;
        this.skipped = skipped;
        this.exclusionsById = exclusionsById;
    }

    public static boolean available() {
        return MOD_FOLDERS.stream().anyMatch(Files::isDirectory) && VanillaWeaponData.available();
    }

    public static ModPool scan() {
        return scan(MOD_FOLDERS);
    }

    public static ModPool scan(List<Path> modFolders) {
        Map<String, PoolMod> modsById = new LinkedHashMap<>();
        List<String> skipped = new ArrayList<>();
        Map<String, String> exclusionsById = new LinkedHashMap<>();
        for (Path modFolder : modFolders) {
            for (Path folder : subfolders(modFolder, skipped)) {
                PoolMod mod = read(folder, skipped);
                if (mod == null) {
                    continue;
                }
                String exclusion = exclusionOf(mod);
                if (exclusion != null) {
                    skipped.add(folder + ": " + exclusion);
                    exclusionsById.putIfAbsent(mod.id(), exclusion);
                } else if (modsById.containsKey(mod.id())) {
                    PoolMod kept = modsById.get(mod.id());
                    PoolMod newer = compareVersions(mod.version(), kept.version()) > 0 ? mod : kept;
                    PoolMod older = newer == mod ? kept : mod;
                    modsById.put(mod.id(), newer);
                    skipped.add(older.folder() + ": older or same copy of " + mod.id() + " (" + older.version() + "), using " + newer.folder() + " ("
                            + newer.version() + ")");
                } else {
                    modsById.put(mod.id(), mod);
                }
            }
        }
        return new ModPool(modsById, skipped, exclusionsById);
    }

    private static String exclusionOf(PoolMod mod) {
        if (neverLoaded(mod.id(), mod.name())) {
            return NEVER_LOADED_REASON;
        }
        if (MOD_UNDER_TEST_IDS.contains(mod.id().toLowerCase(Locale.ROOT))) {
            return MOD_UNDER_TEST_REASON;
        }
        return hasContent(mod) ? null : NO_CONTENT_REASON;
    }

    public static boolean neverLoaded(String modId, String modName) {
        String id = modId == null ? "" : modId.toLowerCase(Locale.ROOT);
        return NEVER_LOADED_MOD_IDS.contains(id) || lettersOf(id).contains(NEVER_LOADED_NAME_MARKER)
                || lettersOf(modName).contains(NEVER_LOADED_NAME_MARKER);
    }

    private static String lettersOf(String text) {
        return text == null ? "" : text.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
    }

    public List<PoolMod> mods() {
        return new ArrayList<>(modsById.values());
    }

    public PoolMod mod(String modId) {
        return modsById.get(modId);
    }

    public String exclusionOf(String modId) {
        return exclusionsById.get(modId);
    }

    public List<String> skipped() {
        return List.copyOf(skipped);
    }

    public List<PoolMod> withDependencies(List<PoolMod> picked) {
        Set<PoolMod> closed = new LinkedHashSet<>();
        for (PoolMod mod : picked) {
            addWithDependencies(mod, closed);
        }
        return closed.stream().sorted((first, second) -> first.id().compareToIgnoreCase(second.id())).toList();
    }

    private void addWithDependencies(PoolMod mod, Set<PoolMod> closed) {
        if (!closed.add(mod)) {
            return;
        }
        for (String dependencyId : mod.dependencyIds()) {
            PoolMod dependency = modsById.get(dependencyId);
            if (dependency != null) {
                addWithDependencies(dependency, closed);
            }
        }
    }

    public boolean dependsOnNeverLoaded(PoolMod mod) {
        return mod.dependencyIds().stream()
                .anyMatch(dependencyId -> neverLoaded(dependencyId, null) || NEVER_LOADED_REASON.equals(exclusionsById.get(dependencyId)));
    }

    public GameContent content(List<String> modIds) {
        List<PoolMod> picked = new ArrayList<>();
        for (String modId : modIds) {
            PoolMod mod = modsById.get(modId.trim());
            if (mod == null || neverLoaded(mod.id(), mod.name())) {
                throw new IllegalArgumentException("Mod " + modId + " is not in the pool");
            }
            picked.add(mod);
        }
        return GameContent.withMods(withDependencies(picked).stream().map(PoolMod::source).toList());
    }

    public static void useContentFromProperty() {
        String modIds = System.getProperty(MODS_PROPERTY);
        Long generatedSeed = Long.getLong(GeneratedContent.SEED_PROPERTY);
        if ((modIds == null || modIds.isBlank()) && generatedSeed == null) {
            return;
        }
        List<GameContent.Source> sources = new ArrayList<>();
        if (modIds != null && !modIds.isBlank()) {
            sources.addAll(scan().content(List.of(modIds.split(","))).sources().stream()
                    .filter(source -> !GameContent.VANILLA_SOURCE_ID.equals(source.modId())).toList());
        }
        if (generatedSeed != null) {
            try {
                sources.add(GeneratedContent.write(Path.of("target", GeneratedContent.MOD_ID + "_" + generatedSeed + "_" + ProcessHandle.current().pid()), generatedSeed));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        GameContent.use(GameContent.withMods(sources));
    }

    private static boolean hasContent(PoolMod mod) {
        Path data = mod.dataFolder();
        return CONTENT_FILES.stream().anyMatch(file -> Files.isRegularFile(data.resolve(file)))
                || Files.isDirectory(data.resolve(VanillaWeaponData.FACTIONS_PATH));
    }

    private static List<Path> subfolders(Path modFolder, List<String> skipped) {
        if (!Files.isDirectory(modFolder)) {
            skipped.add(modFolder + ": no such folder");
            return List.of();
        }
        try (Stream<Path> folders = Files.list(modFolder)) {
            return folders.filter(folder -> Files.isRegularFile(folder.resolve(MOD_INFO_FILE))).sorted().toList();
        } catch (IOException e) {
            skipped.add(modFolder + ": " + e.getClass().getSimpleName());
            return List.of();
        }
    }

    private static PoolMod read(Path folder, List<String> skipped) {
        String text;
        try {
            text = Files.readString(folder.resolve(MOD_INFO_FILE), StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException e) {
            skipped.add(folder + ": unreadable " + MOD_INFO_FILE + " (" + e.getClass().getSimpleName() + ")");
            return null;
        }
        List<String> dependencyIds = new ArrayList<>();
        String id = null;
        String name = null;
        String version = "";
        try {
            JSONObject info = VanillaWeaponData.readLenientJson(folder.resolve(MOD_INFO_FILE));
            id = info.optString("id", null);
            name = info.optString("name", null);
            version = versionOf(info);
            JSONArray dependencies = info.optJSONArray("dependencies");
            for (int index = 0; dependencies != null && index < dependencies.length(); index++) {
                JSONObject dependency = dependencies.optJSONObject(index);
                if (dependency != null && !dependency.optString("id").isBlank()) {
                    dependencyIds.add(dependency.optString("id"));
                }
            }
        } catch (IOException | JSONException | RuntimeException e) {
            skipped.add(folder + ": malformed " + MOD_INFO_FILE + ", id and name read by pattern, dependencies unknown");
        }
        id = id != null ? id : firstMatch(ID_FIELD, text);
        name = name != null ? name : firstMatch(NAME_FIELD, text);
        if (id == null || id.isBlank()) {
            skipped.add(folder + ": no mod id");
            return null;
        }
        return new PoolMod(id, name == null ? id : name.trim(), version, folder, List.copyOf(dependencyIds));
    }

    private static String versionOf(JSONObject info) {
        JSONObject parts = info.optJSONObject("version");
        if (parts == null) {
            return info.optString("version", "").trim();
        }
        return String.join(".", parts.optString("major"), parts.optString("minor"), parts.optString("patch"));
    }

    static int compareVersions(String first, String second) {
        List<String> firstParts = versionParts(first);
        List<String> secondParts = versionParts(second);
        for (int index = 0; index < Math.max(firstParts.size(), secondParts.size()); index++) {
            String firstPart = index < firstParts.size() ? firstParts.get(index) : "";
            String secondPart = index < secondParts.size() ? secondParts.get(index) : "";
            int compared = comparePart(firstPart, secondPart);
            if (compared != 0) {
                return compared;
            }
        }
        return 0;
    }

    private static int comparePart(String firstPart, String secondPart) {
        boolean bothNumbers = !firstPart.isEmpty() && !secondPart.isEmpty() && firstPart.chars().allMatch(Character::isDigit)
                && secondPart.chars().allMatch(Character::isDigit);
        return bothNumbers ? new BigInteger(firstPart).compareTo(new BigInteger(secondPart)) : firstPart.compareToIgnoreCase(secondPart);
    }

    private static List<String> versionParts(String version) {
        List<String> parts = new ArrayList<>();
        Matcher matcher = VERSION_PART.matcher(version == null ? "" : version);
        while (matcher.find()) {
            parts.add(matcher.group());
        }
        return parts;
    }

    private static String firstMatch(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? matcher.group(1) : null;
    }
}
