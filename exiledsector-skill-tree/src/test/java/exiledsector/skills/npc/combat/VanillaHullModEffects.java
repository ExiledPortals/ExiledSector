package exiledsector.skills.npc.combat;

import com.fs.starfarer.api.combat.HullModEffect;
import exiledsector.ProjectFiles;
import exiledsector.skills.npc.modpool.GameContent;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class VanillaHullModEffects {

    private static final String SCRIPTS_PATH = "hullmods";
    private static final Path OUTPUT_FOLDER = Path.of("target", "paper-combat-hullmods");
    private static final int MAX_COMPILE_ROUNDS = 5;

    private final Map<String, Class<?>> classesById;
    private final Map<String, HullModEffect> effectsById = new TreeMap<>();
    private final Map<String, String> unavailableById;

    private VanillaHullModEffects(Map<String, Class<?>> classesById, Map<String, String> unavailableById) {
        this.classesById = classesById;
        this.unavailableById = unavailableById;
    }

    public static VanillaHullModEffects load(VanillaCombatData data) throws IOException {
        ClassLoader scriptLoader = compiledScripts();
        Map<String, Class<?>> classesById = new TreeMap<>();
        Map<String, String> unavailableById = new TreeMap<>();
        for (VanillaCombatData.HullModRow row : data.hullMods().values()) {
            if (row.script().isEmpty()) {
                continue;
            }
            try {
                classesById.put(row.id(), Class.forName(row.script(), false, scriptLoader));
            } catch (ReflectiveOperationException | LinkageError e) {
                unavailableById.put(row.id(), e.getClass().getSimpleName());
            }
        }
        return new VanillaHullModEffects(classesById, unavailableById);
    }

    public HullModEffect effect(String hullModId) {
        Class<?> effectClass = classesById.get(hullModId);
        if (effectClass == null || effectsById.containsKey(hullModId)) {
            return effectsById.get(hullModId);
        }
        try {
            effectsById.put(hullModId, (HullModEffect) effectClass.getDeclaredConstructor().newInstance());
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            effectsById.put(hullModId, null);
            unavailableById.put(hullModId, e.getClass().getSimpleName() + (e.getCause() == null ? "" : ": " + e.getCause()));
        }
        return effectsById.get(hullModId);
    }

    public Map<String, String> unavailable() {
        return unavailableById;
    }

    private static ClassLoader compiledScripts() throws IOException {
        ClassLoader testLoader = VanillaHullModEffects.class.getClassLoader();
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        Path scriptFolder = GameContent.vanillaDataFolder().resolve(SCRIPTS_PATH);
        if (compiler == null || !Files.isDirectory(scriptFolder)) {
            return testLoader;
        }
        Files.createDirectories(OUTPUT_FOLDER);
        List<Path> sources;
        try (Stream<Path> files = Files.list(scriptFolder)) {
            sources = new ArrayList<>(files.filter(path -> path.toString().endsWith(".java")).sorted().toList());
        }
        String classpath = classpath();
        for (int round = 0; round < MAX_COMPILE_ROUNDS && !sources.isEmpty(); round++) {
            Set<Path> failing = compile(compiler, sources, classpath);
            if (failing.isEmpty()) {
                break;
            }
            sources.removeAll(failing);
        }
        return new URLClassLoader(new URL[]{OUTPUT_FOLDER.toUri().toURL()}, testLoader);
    }

    private static Set<Path> compile(JavaCompiler compiler, List<Path> sources, String classpath) throws IOException {
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        try (StandardJavaFileManager fileManager = compiler.getStandardFileManager(diagnostics, null, StandardCharsets.UTF_8)) {
            Iterable<? extends JavaFileObject> units = fileManager.getJavaFileObjectsFromPaths(sources);
            List<String> options = List.of("-classpath", classpath, "-d", OUTPUT_FOLDER.toString(), "-nowarn", "-proc:none", "-encoding", "UTF-8");
            boolean compiled = compiler.getTask(null, fileManager, diagnostics, options, null, units).call();
            if (compiled) {
                return Set.of();
            }
        }
        Set<Path> failing = new TreeSet<>();
        for (Diagnostic<? extends JavaFileObject> diagnostic : diagnostics.getDiagnostics()) {
            if (diagnostic.getKind() == Diagnostic.Kind.ERROR && diagnostic.getSource() != null) {
                failing.add(Path.of(diagnostic.getSource().toUri()));
            }
        }
        return failing.isEmpty() ? new TreeSet<>(sources) : failing;
    }

    private static String classpath() throws IOException {
        List<String> entries = new ArrayList<>();
        Path libs = ProjectFiles.projectRoot().resolve("libs");
        try (Stream<Path> jars = Files.list(libs)) {
            jars.filter(path -> path.toString().endsWith(".jar")).sorted().forEach(path -> entries.add(path.toString()));
        }
        entries.add(System.getProperty("java.class.path"));
        return entries.stream().collect(Collectors.joining(File.pathSeparator));
    }
}
