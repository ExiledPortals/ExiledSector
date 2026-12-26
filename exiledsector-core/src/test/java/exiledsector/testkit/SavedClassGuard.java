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
import exiledsector.items.ItemStore;
import exiledsector.skills.shiptree.ShipSkillData;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.lang.reflect.WildcardType;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

public final class SavedClassGuard {

    public static final String STABLE_ALIAS_PREFIX = "exiledSector.";
    private static final List<Class<?>> CORE_RECORDS = List.of(ShipSkillData.class, ItemStore.class);
    private static final List<Class<?>> SAVED_ROLES = List.of(EveryFrameScript.class, Script.class, CustomCampaignEntityPlugin.class,
            CampaignTerrainPlugin.class, Buff.class, IntelInfoPlugin.class, AbilityPlugin.class, Industry.class, FleetEventListener.class,
            SubmarketPlugin.class, FleetInflater.class, CampaignPlugin.class);
    private static final String MOD_PACKAGE_PREFIX = "exiledsector.";
    private static final String JDK_PACKAGE_PREFIX = "java.";
    private static final Path SAVED_NAMES_FILE = Path.of("src", "test", "resources", "persistence", "saved_class_names.txt");

    private final Path classesRoot;
    private final List<Class<?>> moduleClasses;
    private final Map<String, String> neverSavedReasons;

    public SavedClassGuard(Class<?> moduleClass, Map<String, String> neverSavedReasons) {
        this.classesRoot = classesRootOf(moduleClass);
        this.moduleClasses = classesUnder(classesRoot);
        this.neverSavedReasons = Map.copyOf(neverSavedReasons);
    }

    public static List<Class<?>> withCoreRecords(Collection<Class<?>> moduleRecords) {
        List<Class<?>> savedRecords = new ArrayList<>(CORE_RECORDS);
        savedRecords.addAll(moduleRecords);
        return savedRecords;
    }

    public List<Class<?>> moduleClasses() {
        return moduleClasses;
    }

    public List<Class<?>> savedClasses(Collection<Class<?>> savedRecords) {
        return ownClasses(walk(savedRecords).reachedByName.values()).stream().filter(SavedClassGuard::isConcrete).toList();
    }

    public List<String> problems(Collection<Class<?>> savedRecords, XStream configuredXStream) {
        List<String> problems = new ArrayList<>();
        Set<String> listedNames = listedSavedNames();
        Set<String> savedNames = new TreeSet<>();
        for (Class<?> savedClass : ownClasses(walk(savedRecords).writtenByName.values())) {
            savedNames.add(configuredXStream.getMapper().serializedClass(savedClass));
        }
        savedNames.stream().filter(savedName -> !listedNames.contains(savedName))
                .forEach(savedName -> problems.add("saved under a name missing from " + SAVED_NAMES_FILE + ": " + savedName));
        listedNames.stream().filter(listedName -> !resolves(listedName, configuredXStream))
                .forEach(listedName -> problems.add("saved by a release but no longer loads; alias it again: " + listedName));
        Set<String> moduleClassNames = new TreeSet<>();
        moduleClasses.forEach(moduleClass -> moduleClassNames.add(moduleClass.getName()));
        neverSavedReasons.keySet().stream().filter(neverSavedName -> !moduleClassNames.contains(neverSavedName))
                .forEach(neverSavedName -> problems.add("listed as never saved but gone: " + neverSavedName));
        return problems;
    }

    private List<Class<?>> ownClasses(Collection<Class<?>> reachedClasses) {
        return reachedClasses.stream().filter(moduleClasses::contains).toList();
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

    private static boolean isEnumConstantBody(Class<?> type) {
        return type.getSuperclass() != null && type.getSuperclass().isEnum();
    }

    private static boolean resolves(String savedName, XStream configuredXStream) {
        try {
            configuredXStream.getMapper().realClass(savedName);
            return true;
        } catch (CannotResolveClassException e) {
            return false;
        }
    }

    private SaveWalk walk(Collection<Class<?>> savedRecords) {
        SaveWalk saveWalk = new SaveWalk();
        savedRecords.forEach(savedRecord -> saveWalk.reach(savedRecord, true));
        for (Class<?> moduleClass : moduleClasses) {
            if (playsASavedRole(moduleClass)) {
                saveWalk.reach(moduleClass, true);
            }
        }
        return saveWalk;
    }

    private final class SaveWalk {

        private final Set<Class<?>> reachedTypes = new HashSet<>();
        private final Map<String, Class<?>> reachedByName = new TreeMap<>();
        private final Map<String, Class<?>> writtenByName = new TreeMap<>();

        private void reach(Class<?> savedType, boolean writtenWithItsName) {
            if (savedType.isPrimitive() || savedType.getName().startsWith(JDK_PACKAGE_PREFIX)) {
                return;
            }
            boolean modClass = savedType.getName().startsWith(MOD_PACKAGE_PREFIX);
            if (modClass && writtenWithItsName && isConcrete(savedType)) {
                writtenByName.putIfAbsent(savedType.getName(), savedType);
            }
            if (!reachedTypes.add(savedType)) {
                return;
            }
            if (modClass) {
                reachedByName.put(savedType.getName(), savedType);
                reachFieldsOf(savedType);
            }
            reachModuleSubclassesOf(savedType);
        }

        private void reachModuleSubclassesOf(Class<?> savedType) {
            for (Class<?> moduleClass : moduleClasses) {
                if (moduleClass != savedType && savedType.isAssignableFrom(moduleClass) && !isEnumConstantBody(moduleClass)) {
                    reach(moduleClass, true);
                }
            }
        }

        private void reachFieldsOf(Class<?> savedClass) {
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
                    reach(plain, writtenWithItsName || !isConcrete(plain));
                }
            } else if (fieldType instanceof ParameterizedType parameterized) {
                reachFieldType(parameterized.getRawType(), writtenWithItsName);
                for (Type argument : parameterized.getActualTypeArguments()) {
                    reachFieldType(argument, true);
                }
            } else if (fieldType instanceof GenericArrayType array) {
                reachFieldType(array.getGenericComponentType(), true);
            } else if (fieldType instanceof WildcardType wildcard) {
                Stream.of(wildcard.getUpperBounds()).forEach(bound -> reachFieldType(bound, true));
            } else if (fieldType instanceof TypeVariable<?> variable) {
                Stream.of(variable.getBounds()).forEach(bound -> reachFieldType(bound, true));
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

    private static List<Class<?>> classesUnder(Path classesRoot) {
        List<Class<?>> classes = new ArrayList<>();
        try (Stream<Path> files = Files.walk(classesRoot)) {
            for (Path classFile : files.filter(path -> path.toString().endsWith(".class")).toList()) {
                String relative = classesRoot.relativize(classFile).toString().replace(classFile.getFileSystem().getSeparator(), ".");
                classes.add(load(relative.substring(0, relative.length() - ".class".length())));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return List.copyOf(classes);
    }

    private static Class<?> load(String className) {
        try {
            return Class.forName(className, false, SavedClassGuard.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(className, e);
        }
    }
}
