package exiledsector.testkit;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Script;
import com.fs.starfarer.api.campaign.BuffManagerAPI.Buff;
import com.fs.starfarer.api.campaign.CampaignPlugin;
import com.fs.starfarer.api.campaign.CampaignTerrainPlugin;
import com.fs.starfarer.api.campaign.CustomCampaignEntityPlugin;
import com.fs.starfarer.api.campaign.FleetInflater;
import com.fs.starfarer.api.campaign.SubmarketPlugin;
import com.fs.starfarer.api.campaign.comm.IntelInfoPlugin;
import com.fs.starfarer.api.campaign.econ.Industry;
import com.fs.starfarer.api.campaign.listeners.FleetEventListener;
import com.fs.starfarer.api.characters.AbilityPlugin;
import com.thoughtworks.xstream.XStream;
import com.thoughtworks.xstream.mapper.CannotResolveClassException;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

public final class SavedClassGuard {

    public static final String STABLE_ALIAS_PREFIX = "exiledSector.";
    private static final List<Class<?>> SAVED_ROLES = List.of(EveryFrameScript.class, Script.class, CustomCampaignEntityPlugin.class,
            CampaignTerrainPlugin.class, Buff.class, IntelInfoPlugin.class, AbilityPlugin.class, Industry.class, FleetEventListener.class,
            SubmarketPlugin.class, FleetInflater.class, CampaignPlugin.class);
    private static final String MOD_PACKAGE_PREFIX = "exiledsector.";
    private static final Path SAVED_NAMES_FILE = Path.of("src", "test", "resources", "persistence", "saved_class_names.txt");

    private final Path classesRoot;
    private final Map<String, String> neverSavedReasons;

    public SavedClassGuard(Class<?> moduleClass, Map<String, String> neverSavedReasons) {
        this.classesRoot = classesRootOf(moduleClass);
        this.neverSavedReasons = Map.copyOf(neverSavedReasons);
    }

    public List<Class<?>> savedClasses(Collection<Class<?>> sectorDataRecords) {
        return List.copyOf(walk(sectorDataRecords).reachedByName.values());
    }

    public List<String> problems(Collection<Class<?>> sectorDataRecords, XStream configuredXStream) {
        List<String> problems = new ArrayList<>();
        Set<String> listedNames = listedSavedNames();
        Set<String> savedUnderClassName = new TreeSet<>();
        for (Class<?> savedClass : classesWrittenByName(sectorDataRecords)) {
            if (configuredXStream.getMapper().serializedClass(savedClass).equals(savedClass.getName())) {
                savedUnderClassName.add(savedClass.getName());
            }
        }
        savedUnderClassName.stream().filter(savedName -> !listedNames.contains(savedName))
                .forEach(savedName -> problems.add("saved but not in " + SAVED_NAMES_FILE + ": " + savedName));
        listedNames.stream().filter(listedName -> !resolves(listedName, configuredXStream))
                .forEach(listedName -> problems.add("saved by a release but no longer loads; alias it in MovedClassAliases: " + listedName));
        Set<String> moduleClassNames = new TreeSet<>();
        moduleClasses().forEach(moduleClass -> moduleClassNames.add(moduleClass.getName()));
        neverSavedReasons.keySet().stream().filter(neverSavedName -> !moduleClassNames.contains(neverSavedName))
                .forEach(neverSavedName -> problems.add("listed as never saved but gone: " + neverSavedName));
        return problems;
    }

    public List<Class<?>> moduleClasses() {
        List<Class<?>> classes = new ArrayList<>();
        try (Stream<Path> files = Files.walk(classesRoot)) {
            for (Path classFile : files.filter(path -> path.toString().endsWith(".class")).toList()) {
                String relative = classesRoot.relativize(classFile).toString().replace(classFile.getFileSystem().getSeparator(), ".");
                classes.add(load(relative.substring(0, relative.length() - ".class".length())));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return classes;
    }

    private List<Class<?>> classesWrittenByName(Collection<Class<?>> sectorDataRecords) {
        return List.copyOf(walk(sectorDataRecords).writtenByName.values());
    }

    private Set<String> listedSavedNames() {
        Path listFile = classesRoot.getParent().getParent().resolve(SAVED_NAMES_FILE);
        if (!Files.exists(listFile)) {
            return Set.of();
        }
        try (Stream<String> lines = Files.lines(listFile)) {
            return new TreeSet<>(lines.map(String::trim).filter(line -> !line.isEmpty()).toList());
        } catch (IOException e) {
            throw new UncheckedIOException(listFile.toString(), e);
        }
    }

    private boolean playsASavedRole(Class<?> moduleClass) {
        return isConcrete(moduleClass) && !neverSavedReasons.containsKey(moduleClass.getName())
                && SAVED_ROLES.stream().anyMatch(role -> role.isAssignableFrom(moduleClass));
    }

    private static boolean isConcrete(Class<?> type) {
        return !type.isInterface() && !Modifier.isAbstract(type.getModifiers()) || type.isEnum();
    }

    private static boolean resolves(String savedName, XStream configuredXStream) {
        try {
            configuredXStream.getMapper().realClass(savedName);
            return true;
        } catch (CannotResolveClassException e) {
            return false;
        }
    }

    private SaveWalk walk(Collection<Class<?>> sectorDataRecords) {
        SaveWalk saveWalk = new SaveWalk();
        sectorDataRecords.forEach(sectorDataRecord -> saveWalk.reach(sectorDataRecord, true));
        for (Class<?> moduleClass : moduleClasses()) {
            if (playsASavedRole(moduleClass)) {
                saveWalk.reach(moduleClass, true);
            }
        }
        return saveWalk;
    }

    private static final class SaveWalk {

        private final Map<String, Class<?>> reachedByName = new TreeMap<>();
        private final Map<String, Class<?>> writtenByName = new TreeMap<>();

        private void reach(Class<?> savedClass, boolean writtenWithItsName) {
            if (!savedClass.getName().startsWith(MOD_PACKAGE_PREFIX)) {
                return;
            }
            if (writtenWithItsName && isConcrete(savedClass)) {
                writtenByName.putIfAbsent(savedClass.getName(), savedClass);
            }
            if (reachedByName.putIfAbsent(savedClass.getName(), savedClass) != null) {
                return;
            }
            for (Class<?> declaring = savedClass; declaring != null && declaring.getName().startsWith(MOD_PACKAGE_PREFIX);
                    declaring = declaring.getSuperclass()) {
                for (Field field : declaring.getDeclaredFields()) {
                    if (!Modifier.isStatic(field.getModifiers()) && !Modifier.isTransient(field.getModifiers())) {
                        reachFieldType(field.getGenericType(), false);
                    }
                }
            }
        }

        private void reachFieldType(Type fieldType, boolean writtenWithItsName) {
            if (fieldType instanceof Class<?> plain) {
                if (plain.isArray()) {
                    reachFieldType(plain.getComponentType(), true);
                } else {
                    reach(plain, writtenWithItsName);
                }
            } else if (fieldType instanceof ParameterizedType parameterized) {
                reachFieldType(parameterized.getRawType(), writtenWithItsName);
                for (Type argument : parameterized.getActualTypeArguments()) {
                    reachFieldType(argument, true);
                }
            } else if (fieldType instanceof GenericArrayType array) {
                reachFieldType(array.getGenericComponentType(), true);
            }
        }
    }

    private static Path classesRootOf(Class<?> moduleClass) {
        try {
            Path root = Path.of(moduleClass.getProtectionDomain().getCodeSource().getLocation().toURI());
            if (!Files.isDirectory(root)) {
                throw new IllegalStateException(moduleClass.getName() + " was not loaded from a classes directory: " + root);
            }
            return root;
        } catch (URISyntaxException e) {
            throw new IllegalStateException(moduleClass.getName(), e);
        }
    }

    private static Class<?> load(String className) {
        try {
            return Class.forName(className, false, SavedClassGuard.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(className, e);
        }
    }
}
