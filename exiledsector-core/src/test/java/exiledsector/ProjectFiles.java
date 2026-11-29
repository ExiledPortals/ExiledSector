package exiledsector;

import org.json.CDL;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class ProjectFiles {

    public static final String ROOT_PROPERTY = "exiledsector.root";
    private static final Path ROOT_MARKER = Path.of("data/skilltrees/skill_types.json");
    private static final Path MAIN_SOURCES = Path.of("src/main/java");
    private static final Pattern MODULE = Pattern.compile("<module>([^<]+)</module>");
    private static final char ESCAPED_QUOTE = '\u001f';

    private ProjectFiles() {
    }

    public static Path projectRoot() {
        String override = System.getProperty(ROOT_PROPERTY);
        if (override != null && !override.isBlank()) {
            return Path.of(override).toAbsolutePath();
        }
        Path workingDirectory = Path.of("").toAbsolutePath();
        if (Files.isRegularFile(workingDirectory.resolve(ROOT_MARKER))) {
            return workingDirectory;
        }
        Path fromClasses = rootAboveCompiledClasses();
        return fromClasses != null ? fromClasses : workingDirectory;
    }

    private static Path rootAboveCompiledClasses() {
        CodeSource codeSource = ProjectFiles.class.getProtectionDomain().getCodeSource();
        if (codeSource == null || codeSource.getLocation() == null) {
            return null;
        }
        try {
            for (Path candidate = Path.of(codeSource.getLocation().toURI()); candidate != null; candidate = candidate.getParent()) {
                if (Files.isRegularFile(candidate.resolve(ROOT_MARKER))) {
                    return candidate;
                }
            }
        } catch (URISyntaxException | IllegalArgumentException e) {
            return null;
        }
        return null;
    }

    public static Path gameFile(String gamePath) {
        return projectRoot().resolve(gamePath);
    }

    public static List<Path> moduleRoots() throws IOException {
        Matcher module = MODULE.matcher(Files.readString(projectRoot().resolve("pom.xml"), StandardCharsets.UTF_8));
        List<Path> roots = new ArrayList<>();
        while (module.find()) {
            roots.add(projectRoot().resolve(module.group(1)));
        }
        return roots;
    }

    public static List<Path> mainSourceRoots() throws IOException {
        return moduleRoots().stream().map(module -> module.resolve(MAIN_SOURCES)).toList();
    }

    public static Map<String, Path> mainSources() throws IOException {
        Map<String, Path> sourcesByRelativePath = new TreeMap<>();
        for (Path root : mainSourceRoots()) {
            try (Stream<Path> files = Files.walk(root)) {
                for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                    sourcesByRelativePath.put(root.relativize(file).toString().replace('\\', '/'), file);
                }
            }
        }
        return sourcesByRelativePath;
    }

    public static Path mainSource(String relativePath) throws IOException {
        Path source = mainSources().get(relativePath.replace('\\', '/'));
        if (source == null) {
            throw new IllegalArgumentException("No main source " + relativePath);
        }
        return source;
    }

    public static JSONObject readJson(Path path) throws IOException, JSONException {
        return new JSONObject(Files.readString(path, StandardCharsets.UTF_8));
    }

    public static JSONArray csvRows(String gamePath) throws IOException, JSONException {
        return csvRows(gameFile(gamePath));
    }

    public static JSONArray csvRows(Path path) throws IOException, JSONException {
        return csvRowsOf(Files.readString(path, StandardCharsets.UTF_8));
    }

    public static JSONArray csvRowsOf(String csv) throws JSONException {
        JSONArray rows = CDL.toJSONArray(withEscapedQuotesMarked(csv.replace("\r\n", "\n")));
        if (rows != null) {
            for (int index = 0; index < rows.length(); index++) {
                restoreEscapedQuotes(rows.getJSONObject(index));
            }
        }
        return rows;
    }

    private static String withEscapedQuotesMarked(String csv) {
        StringBuilder marked = new StringBuilder(csv.length());
        boolean inQuotes = false;
        for (int index = 0; index < csv.length(); index++) {
            char character = csv.charAt(index);
            if (inQuotes && character == '"' && index + 1 < csv.length() && csv.charAt(index + 1) == '"') {
                marked.append(ESCAPED_QUOTE);
                index++;
            } else {
                if (character == '"') {
                    inQuotes = !inQuotes;
                }
                marked.append(character);
            }
        }
        return marked.toString();
    }

    private static void restoreEscapedQuotes(JSONObject row) throws JSONException {
        String[] keys = JSONObject.getNames(row);
        for (String key : keys == null ? new String[0] : keys) {
            if (row.get(key) instanceof String value && value.indexOf(ESCAPED_QUOTE) >= 0) {
                row.put(key, value.replace(ESCAPED_QUOTE, '"'));
            }
        }
    }
}
