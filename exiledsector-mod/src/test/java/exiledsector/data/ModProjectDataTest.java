package exiledsector.data;

import exiledsector.ExiledSectorModPlugin;
import exiledsector.ProjectFiles;
import exiledsector.compat.GraphicsLibCompat;
import exiledsector.i18n.LocaleChain;
import exiledsector.i18n.RealCatalogue;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModProjectDataTest {

    private static final List<String> CLASS_NAMING_FILES = List.of("data", "mod_info.json");
    private static final Pattern CLASS_NAME = Pattern.compile("\\bexiledsector(?:\\.[a-z]\\w*)*\\.[A-Z][\\w$]*");
    private static final Pattern FORBIDDEN_API = Pattern.compile(
            "java\\.lang\\.reflect\\.|\\bjava\\.io\\.File\\b|java\\.nio\\.file\\.|\\.getDeclaredMethod\\(|\\.getDeclaredField\\(|\\.getMethod\\(|\\.setAccessible\\(");
    private static final String REFLECTION_WORKAROUND = "exiledsector/ui/refit/UiReflection.java";
    private static final String GRAPHICS_LIB_PACKAGE = "org.dark.";
    private static final List<String> GRAPHICS_LIB_BRIDGE = List.of("exiledsector/compat/GraphicsLibCompat.java", "exiledsector/compat/GraphicsLibGlow.java");
    private static final String GRAPHICS_LIB_CHECK = "exiledsector/compat/GraphicsLibCompat.java";
    private static final Pattern LITERAL_TRANSLATION_KEY = Pattern.compile("Translation\\.(?:text|msg|styled|gameText)\\(\\s*\"([^\"]+)\"");
    private static final List<String> PLURAL_FORMS = List.of(".one", ".other");
    private static final String METADATA_PREFIX = "meta.";

    @Test
    void theParentPomCarriesTheModVersionAndEveryModuleInheritsIt() throws Exception {
        Element parentPom = pom("pom.xml");
        String modVersion = childText(parentPom, "version");
        List<String> violations = new ArrayList<>();
        if (!modVersion.equals(modInfoVersion())) {
            violations.add("pom.xml has version " + modVersion + " but mod_info.json has " + modInfoVersion());
        }
        for (String module : modules(parentPom)) {
            Element modulePom = pom(module + "/pom.xml");
            String inherited = childText(childElement(modulePom, "parent"), "version");
            if (!modVersion.equals(inherited)) {
                violations.add(module + " names parent version " + inherited);
            }
            if (childText(modulePom, "version") != null) {
                violations.add(module + " sets its own version instead of taking the parent's");
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void everyOfOurClassesNamedInDataFilesResolves() throws IOException {
        Map<String, TreeSet<String>> filesByClassName = classNamesInDataFiles();
        assertTrue(filesByClassName.containsKey(ExiledSectorModPlugin.class.getName()), filesByClassName.keySet().toString());

        List<String> violations = new ArrayList<>();
        filesByClassName.forEach((className, files) -> {
            if (!resolves(className)) {
                violations.add(className + " in " + files);
            }
        });
        assertEquals(List.of(), violations);
    }

    @Test
    void noModCodeUsesApisThatStarsectorBlocksForScripts() throws IOException {
        List<String> violations = new ArrayList<>();
        for (Map.Entry<String, Path> source : ProjectFiles.mainSources().entrySet()) {
            boolean reflectionWorkaround = source.getKey().equals(REFLECTION_WORKAROUND);
            List<String> lines = Files.readAllLines(source.getValue(), StandardCharsets.UTF_8);
            for (int index = 0; index < lines.size(); index++) {
                String line = lines.get(index);
                if (FORBIDDEN_API.matcher(line).find() && !(reflectionWorkaround && line.contains("Class.forName("))) {
                    violations.add(source.getKey() + ":" + (index + 1) + ": " + line.trim());
                }
            }
        }
        assertTrue(ProjectFiles.mainSources().containsKey(REFLECTION_WORKAROUND), "the sandbox exemption names a missing file: " + REFLECTION_WORKAROUND);
        assertEquals(List.of(), violations, "Starsector throws SecurityException for these in mod code; use java.lang.invoke.MethodHandles"
                + " or the game's own file APIs, and in " + REFLECTION_WORKAROUND + " load reflection types only by name");
    }

    @Test
    void onlyTheBridgeClassesTouchGraphicsLibTypesAndTheCompatCheckOnlyNamesThem() throws IOException {
        List<String> violations = new ArrayList<>();
        for (Map.Entry<String, Path> source : ProjectFiles.mainSources().entrySet()) {
            String code = Files.readString(source.getValue(), StandardCharsets.UTF_8);
            if (code.contains(GRAPHICS_LIB_PACKAGE) && !GRAPHICS_LIB_BRIDGE.contains(source.getKey())) {
                violations.add(source.getKey() + " mentions GraphicsLib types");
            }
        }
        String compatCheck = Files.readString(ProjectFiles.mainSource(GRAPHICS_LIB_CHECK), StandardCharsets.UTF_8);
        compatCheck.lines().filter(line -> line.contains(GRAPHICS_LIB_PACKAGE) && !line.contains("\"" + GRAPHICS_LIB_PACKAGE))
                .forEach(line -> violations.add(GRAPHICS_LIB_CHECK + " uses a GraphicsLib type: " + line.trim()));
        assertEquals(List.of(), violations);
    }

    @Test
    void everyLiteralTranslationKeyExistsInTheEnglishCatalogue() throws Exception {
        JSONObject english = new JSONObject(RealCatalogue.entries(LocaleChain.ENGLISH));
        List<String> violations = new ArrayList<>();
        for (LiteralKey literal : literalTranslationKeys()) {
            if (!isDefined(english, literal.key())) {
                violations.add(literal.sourceName() + ": " + literal.key());
            }
        }
        assertEquals(List.of(), violations);
    }

    private record LiteralKey(String sourceName, Path source, String key) {
    }

    private static List<LiteralKey> literalTranslationKeys() throws IOException {
        List<LiteralKey> keys = new ArrayList<>();
        for (Map.Entry<String, Path> source : ProjectFiles.mainSources().entrySet()) {
            Matcher matcher = LITERAL_TRANSLATION_KEY.matcher(Files.readString(source.getValue(), StandardCharsets.UTF_8));
            while (matcher.find()) {
                String key = matcher.group(1);
                if (!key.endsWith(".") && !key.startsWith(METADATA_PREFIX)) {
                    keys.add(new LiteralKey(source.getKey(), source.getValue(), key));
                }
            }
        }
        return keys;
    }

    private static boolean isDefined(JSONObject catalogue, String key) {
        return catalogue.has(key) || PLURAL_FORMS.stream().anyMatch(form -> catalogue.has(key + form));
    }

    private static Map<String, TreeSet<String>> classNamesInDataFiles() throws IOException {
        Map<String, TreeSet<String>> filesByClassName = new TreeMap<>();
        for (String root : CLASS_NAMING_FILES) {
            Path rootPath = ProjectFiles.gameFile(root);
            if (!Files.exists(rootPath)) {
                continue;
            }
            try (Stream<Path> files = Files.walk(rootPath)) {
                for (Path file : files.filter(Files::isRegularFile).toList()) {
                    Matcher matcher = CLASS_NAME.matcher(new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1));
                    while (matcher.find()) {
                        String relativeFile = ProjectFiles.projectRoot().relativize(file.toAbsolutePath()).toString().replace('\\', '/');
                        filesByClassName.computeIfAbsent(matcher.group(), className -> new TreeSet<>()).add(relativeFile);
                    }
                }
            }
        }
        return filesByClassName;
    }

    private static boolean resolves(String className) {
        try {
            Class.forName(className, false, ModProjectDataTest.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    private static Element pom(String path) throws Exception {
        return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(ProjectFiles.gameFile(path).toFile()).getDocumentElement();
    }

    /*
     * @sps mod-project.manifest-version
     * @what Read the game manifest version for comparison with the Maven parent.
     * @params none
     * @returns Dotted version including the patch label and any release candidate suffix.
     * @sideEffects Reads mod_info.json from the project root.
     * @throws Exception - The manifest cannot be read or its version is incomplete or malformed.
     */
    private static String modInfoVersion() throws Exception {
        JSONObject version = ProjectFiles.readJson(ProjectFiles.gameFile("mod_info.json")).getJSONObject("version");
        String patch = version.get("patch").toString();
        if (!patch.matches("[0-9]+(?:-RC[0-9]+)?")) {
            throw new JSONException("Invalid patch version " + patch);
        }
        return version.getInt("major") + "." + version.getInt("minor") + "." + patch;
    }

    private static List<String> modules(Element parentPom) {
        List<String> modules = new ArrayList<>();
        for (Node node = childElement(parentPom, "modules").getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element) {
                modules.add(element.getTextContent().trim());
            }
        }
        return modules;
    }

    private static String childText(Element parent, String name) {
        Element child = childElement(parent, name);
        return child == null ? null : child.getTextContent().trim();
    }

    private static Element childElement(Element parent, String name) {
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && element.getTagName().equals(name)) {
                return element;
            }
        }
        return null;
    }
}
