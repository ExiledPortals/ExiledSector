package exiledsector.skills.npc.modpool;

import exiledsector.skills.npc.weapon.VanillaWeaponData;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

public final class GameContent {

    public static final String VANILLA_SOURCE_ID = "vanilla";
    public static final String UNKNOWN_SOURCE_ID = "a loaded mod";
    public static final String SOURCE_KEY = "\u0000source";
    public static final String FACTION_EXTENSION = ".faction";
    private static final String ID_COLUMN = "id";
    private static final String GAME_DATA_PREFIX = "data/";
    private static final String COMMENT_PREFIX = "#";
    private static Path vanillaDataFolder = VanillaWeaponData.GAME_DATA_FOLDER;
    private static GameContent current = vanilla();

    public record Source(String modId, Path dataFolder) {
    }

    private final List<Source> sources;
    private final List<String> skipped = new ArrayList<>();
    private final Map<Path, Map<String, Path>> filesByFolder = new ConcurrentHashMap<>();

    private GameContent(List<Source> sources) {
        this.sources = List.copyOf(sources);
    }

    public static GameContent vanilla() {
        return new GameContent(List.of(new Source(VANILLA_SOURCE_ID, vanillaDataFolder)));
    }

    public static GameContent withMods(List<Source> modSources) {
        List<Source> sources = new ArrayList<>();
        sources.add(new Source(VANILLA_SOURCE_ID, vanillaDataFolder));
        sources.addAll(modSources);
        return new GameContent(sources);
    }

    public static GameContent of(List<Source> sources) {
        return new GameContent(sources);
    }

    public static GameContent current() {
        return current;
    }

    public static void use(GameContent content) {
        current = content;
    }

    public static Path vanillaDataFolder() {
        return vanillaDataFolder;
    }

    public static void useVanillaDataFolder(Path dataFolder) {
        vanillaDataFolder = dataFolder;
        current = vanilla();
    }

    public List<Source> sources() {
        return sources;
    }

    public List<String> modIds() {
        return sources.stream().map(Source::modId).filter(modId -> !VANILLA_SOURCE_ID.equals(modId)).toList();
    }

    public boolean modded() {
        return sources.size() > 1;
    }

    public List<String> skipped() {
        return List.copyOf(skipped);
    }

    public void skip(String modId, String what, String why) {
        skipped.add(modId + ": " + what + " (" + why + ")");
    }

    public List<Map<String, String>> csvRows(String relativePath) {
        return csvRows(relativePath, ID_COLUMN);
    }

    public List<Map<String, String>> csvRows(String relativePath, String idColumn) {
        Map<String, Map<String, String>> rowsById = new LinkedHashMap<>();
        for (Source source : sources) {
            Path csvFile = source.dataFolder().resolve(relativePath);
            if (!Files.isRegularFile(csvFile)) {
                continue;
            }
            List<Map<String, String>> rows;
            try {
                rows = VanillaWeaponData.csvRows(csvFile);
            } catch (IOException | RuntimeException e) {
                skip(source.modId(), relativePath, e.getClass().getSimpleName());
                continue;
            }
            if (!rows.isEmpty() && rows.stream().noneMatch(row -> row.containsKey(idColumn))) {
                skip(source.modId(), relativePath, "no id column");
                continue;
            }
            for (Map<String, String> row : rows) {
                String rowId = row.getOrDefault(idColumn, "").trim();
                if (!rowId.isEmpty() && !rowId.startsWith(COMMENT_PREFIX)) {
                    row.put(SOURCE_KEY, source.modId());
                    rowsById.put(rowId, row);
                }
            }
        }
        return new ArrayList<>(rowsById.values());
    }

    public static String dataRelative(String gamePath) {
        return gamePath.startsWith(GAME_DATA_PREFIX) ? gamePath.substring(GAME_DATA_PREFIX.length()) : gamePath;
    }

    public static String sourceOf(Map<String, String> row) {
        return row.getOrDefault(SOURCE_KEY, VANILLA_SOURCE_ID);
    }

    public Path file(String relativePath) {
        for (int index = sources.size() - 1; index >= 0; index--) {
            Path file = sources.get(index).dataFolder().resolve(relativePath);
            Path found = file.getParent() == null ? null : filesIn(file.getParent()).get(lowerCaseName(file));
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private Map<String, Path> filesIn(Path folder) {
        return filesByFolder.computeIfAbsent(folder, GameContent::listFiles);
    }

    private static Map<String, Path> listFiles(Path folder) {
        Map<String, Path> filesByName = new HashMap<>();
        if (!Files.isDirectory(folder)) {
            return filesByName;
        }
        try (Stream<Path> listed = Files.list(folder)) {
            listed.filter(Files::isRegularFile).forEach(path -> filesByName.put(lowerCaseName(path), path));
        } catch (IOException | UncheckedIOException e) {
            return Map.of();
        }
        return filesByName;
    }

    private static String lowerCaseName(Path file) {
        return file.getFileName().toString().toLowerCase(Locale.ROOT);
    }

    public List<Path> files(String relativeFolder, String extension, boolean recursive) {
        Map<String, Path> filesByRelativePath = new LinkedHashMap<>();
        for (Source source : sources) {
            Path folder = source.dataFolder().resolve(relativeFolder);
            if (!Files.isDirectory(folder)) {
                continue;
            }
            try (Stream<Path> found = recursive ? Files.walk(folder) : Files.list(folder)) {
                found.filter(path -> path.toString().endsWith(extension) && Files.isRegularFile(path)).sorted()
                        .forEach(path -> filesByRelativePath.put(folder.relativize(path).toString().toLowerCase(Locale.ROOT), path));
            } catch (IOException | RuntimeException e) {
                skip(source.modId(), relativeFolder, e.getClass().getSimpleName());
            }
        }
        return new ArrayList<>(filesByRelativePath.values());
    }

    public String modOf(Path file) {
        for (int index = sources.size() - 1; index >= 0; index--) {
            if (file.startsWith(sources.get(index).dataFolder())) {
                return sources.get(index).modId();
            }
        }
        return VANILLA_SOURCE_ID;
    }

    public JSONObject json(Path file) {
        if (file == null) {
            return null;
        }
        try {
            return VanillaWeaponData.readLenientJson(file);
        } catch (IOException | JSONException | RuntimeException e) {
            skip(modOf(file), file.getFileName().toString(), "unreadable JSON: " + e.getClass().getSimpleName());
            return null;
        }
    }

    public JSONObject mergedJsonFile(String relativePath) {
        JSONObject merged = null;
        for (Source source : sources) {
            Path file = source.dataFolder().resolve(relativePath);
            JSONObject overlay = Files.isRegularFile(file) ? json(file) : null;
            if (overlay == null) {
                continue;
            }
            try {
                if (merged == null) {
                    merged = overlay;
                } else {
                    merge(merged, overlay);
                }
            } catch (JSONException e) {
                skip(source.modId(), relativePath, "cannot merge: " + e.getMessage());
            }
        }
        return merged;
    }

    public List<JSONObject> factions() {
        List<JSONObject> factions = new ArrayList<>();
        Map<String, String> modIdsByFileName = new LinkedHashMap<>();
        mergedJson(VanillaWeaponData.FACTIONS_PATH, FACTION_EXTENSION, modIdsByFileName).forEach((fileName, faction) -> {
            if (faction.optString(ID_COLUMN).isBlank()) {
                skip(modIdsByFileName.get(fileName), fileName, "no faction id, so it patches a faction no loaded mod has");
            } else {
                factions.add(faction);
            }
        });
        return factions;
    }

    public Map<String, String> modIdsByFaction() {
        Map<String, String> modIdsByFileName = new LinkedHashMap<>();
        Map<String, String> modIdsByFaction = new LinkedHashMap<>();
        mergedJson(VanillaWeaponData.FACTIONS_PATH, FACTION_EXTENSION, modIdsByFileName).forEach((fileName, faction) -> {
            String factionId = faction.optString(ID_COLUMN).trim();
            if (!factionId.isEmpty()) {
                modIdsByFaction.putIfAbsent(factionId, modIdsByFileName.get(fileName));
            }
        });
        return modIdsByFaction;
    }

    public List<JSONObject> mergedJson(String relativeFolder, String extension) {
        return new ArrayList<>(mergedJson(relativeFolder, extension, new LinkedHashMap<>()).values());
    }

    private Map<String, JSONObject> mergedJson(String relativeFolder, String extension, Map<String, String> modIdsByFileName) {
        Map<String, JSONObject> mergedByName = new LinkedHashMap<>();
        for (Source source : sources) {
            Path folder = source.dataFolder().resolve(relativeFolder);
            if (!Files.isDirectory(folder)) {
                continue;
            }
            List<Path> found;
            try (Stream<Path> listed = Files.list(folder)) {
                found = listed.filter(path -> path.toString().endsWith(extension) && Files.isRegularFile(path)).sorted().toList();
            } catch (IOException | RuntimeException e) {
                skip(source.modId(), relativeFolder, e.getClass().getSimpleName());
                continue;
            }
            for (Path file : found) {
                JSONObject overlay = json(file);
                if (overlay == null) {
                    continue;
                }
                String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
                JSONObject base = mergedByName.get(name);
                try {
                    if (base == null) {
                        mergedByName.put(name, overlay);
                        modIdsByFileName.put(name, source.modId());
                    } else {
                        merge(base, overlay);
                    }
                } catch (JSONException e) {
                    skip(source.modId(), file.getFileName().toString(), "cannot merge: " + e.getMessage());
                }
            }
        }
        return mergedByName;
    }

    static void merge(JSONObject base, JSONObject overlay) throws JSONException {
        Iterator<?> keys = overlay.keys();
        while (keys.hasNext()) {
            String key = String.valueOf(keys.next());
            Object overlayValue = overlay.get(key);
            Object baseValue = base.opt(key);
            if (baseValue instanceof JSONObject baseObject && overlayValue instanceof JSONObject overlayObject) {
                merge(baseObject, overlayObject);
            } else if (baseValue instanceof JSONArray baseArray && overlayValue instanceof JSONArray overlayArray) {
                for (int index = 0; index < overlayArray.length(); index++) {
                    baseArray.put(overlayArray.get(index));
                }
            } else {
                base.put(key, overlayValue);
            }
        }
    }
}
