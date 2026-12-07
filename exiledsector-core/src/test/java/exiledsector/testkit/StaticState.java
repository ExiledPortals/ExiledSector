package exiledsector.testkit;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import org.apache.log4j.Logger;
import org.mockito.ArgumentMatchers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import java.util.zip.ZipFile;

final class StaticState {

    private static final String MOD_PACKAGE_PATH = "exiledsector/";
    private static final String MAIN_CLASS_PATH_PROPERTY = "exiledsector.test.mainClassPath";
    private static List<Field> trackedFields;

    private final List<FieldValue> values;

    private StaticState(List<FieldValue> values) {
        this.values = values;
    }

    static StaticState capture() {
        List<FieldValue> values = new ArrayList<>();
        for (Field field : trackedFields()) {
            values.add(FieldValue.of(field, null, 0));
        }
        return new StaticState(values);
    }

    void restore() {
        for (FieldValue value : values) {
            value.restore();
        }
    }

    static synchronized List<Field> trackedFields() {
        if (trackedFields == null) {
            trackedFields = findTrackedFields();
        }
        return trackedFields;
    }

    private static List<Field> findTrackedFields() {
        ClassLoader loader = StaticState.class.getClassLoader();
        List<Field> fields = new ArrayList<>();
        try (MockedStatic<Global> global = Mockito.mockStatic(Global.class)) {
            global.when(Global::getSettings).thenReturn(Mockito.mock(SettingsAPI.class));
            global.when(() -> Global.getLogger(ArgumentMatchers.any())).thenAnswer(call -> Logger.getLogger(call.<Class<?>>getArgument(0)));
            for (String className : modClassNames()) {
                fields.addAll(trackedFieldsOf(className, loader));
            }
        }
        return fields;
    }

    private static List<Field> trackedFieldsOf(String className, ClassLoader loader) {
        List<Field> fields = new ArrayList<>();
        try {
            Class<?> type = Class.forName(className, false, loader);
            for (Field field : type.getDeclaredFields()) {
                if (holdsState(field)) {
                    fields.add(field);
                }
            }
            if (!fields.isEmpty()) {
                Class.forName(className, true, loader);
                fields.forEach(field -> field.setAccessible(true));
            }
        } catch (ClassNotFoundException | LinkageError | RuntimeException unloadable) {
            System.err.println("StaticState skips " + className + ": " + unloadable);
            return List.of();
        }
        return fields;
    }

    private static boolean holdsState(Field field) {
        int modifiers = field.getModifiers();
        if (!Modifier.isStatic(modifiers) || field.isSynthetic()) {
            return false;
        }
        return holdsValue(field);
    }

    private static boolean holdsValue(Field field) {
        return !Modifier.isFinal(field.getModifiers()) || isContainer(field.getType()) || isModType(field.getType());
    }

    private static boolean isModType(Class<?> type) {
        return type.getName().startsWith("exiledsector.") && !type.isEnum();
    }

    private static boolean isModObject(Object value) {
        return value != null && isModType(value.getClass()) && !value.getClass().getName().contains("$MockitoMock$");
    }

    private static boolean isContainer(Class<?> type) {
        return Map.class.isAssignableFrom(type) || Collection.class.isAssignableFrom(type) || type.isArray() || type == AtomicReference.class
                || type == AtomicInteger.class || type == AtomicLong.class || type == AtomicBoolean.class;
    }

    private static Set<String> modClassNames() {
        String mainClassPath = System.getProperty(MAIN_CLASS_PATH_PROPERTY);
        boolean explicitMainClasses = mainClassPath != null;
        Path projectRoot = Path.of("").toAbsolutePath();
        Set<String> classNames = new TreeSet<>();
        for (String entry : (explicitMainClasses ? mainClassPath : System.getProperty("java.class.path")).split(File.pathSeparator)) {
            Path path = Path.of(entry).toAbsolutePath();
            String normalised = path.toString().replace('\\', '/');
            boolean mainOutput = path.startsWith(projectRoot) && !normalised.contains("test-classes") && !normalised.endsWith("-tests.jar")
                    && !normalised.contains("/libs/");
            if (!explicitMainClasses && !mainOutput) {
                continue;
            }
            if (Files.isDirectory(path)) {
                classNames.addAll(classNamesInDirectory(path));
            } else if (normalised.endsWith(".jar")) {
                classNames.addAll(classNamesInJar(path));
            }
        }
        return classNames;
    }

    private static List<String> classNamesInDirectory(Path directory) {
        Path packageRoot = directory.resolve(MOD_PACKAGE_PATH);
        if (!Files.isDirectory(packageRoot)) {
            return List.of();
        }
        try (Stream<Path> files = Files.walk(packageRoot)) {
            return files.map(file -> directory.relativize(file).toString().replace('\\', '/')).filter(StaticState::isClassFile)
                    .map(StaticState::className).toList();
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
    }

    private static List<String> classNamesInJar(Path jar) {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            return zip.stream().map(entry -> entry.getName()).filter(name -> name.startsWith(MOD_PACKAGE_PATH) && isClassFile(name))
                    .map(StaticState::className).toList();
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
    }

    private static boolean isClassFile(String relativePath) {
        return relativePath.endsWith(".class") && !relativePath.endsWith("module-info.class") && !relativePath.endsWith("package-info.class");
    }

    private static String className(String relativePath) {
        return relativePath.substring(0, relativePath.length() - ".class".length()).replace('/', '.');
    }

    private record FieldValue(Field field, Object owner, Object reference, Object contents, List<FieldValue> nested) {

        private static final int MAX_NESTING = 2;

        static FieldValue of(Field field, Object owner, int depth) {
            try {
                Object reference = field.get(owner);
                List<FieldValue> nested = depth < MAX_NESTING && isModObject(reference) ? instanceFieldsOf(reference, depth + 1) : List.of();
                return new FieldValue(field, owner, reference, copyOf(reference), nested);
            } catch (IllegalAccessException inaccessible) {
                throw new IllegalStateException(inaccessible);
            }
        }

        private static List<FieldValue> instanceFieldsOf(Object object, int depth) {
            List<FieldValue> values = new ArrayList<>();
            for (Class<?> type = object.getClass(); type != null && isModType(type); type = type.getSuperclass()) {
                for (Field field : type.getDeclaredFields()) {
                    if (!Modifier.isStatic(field.getModifiers()) && !field.isSynthetic() && holdsValue(field) && field.trySetAccessible()) {
                        values.add(of(field, object, depth));
                    }
                }
            }
            return values;
        }

        void restore() {
            try {
                if (!Modifier.isFinal(field.getModifiers()) && field.get(owner) != reference) {
                    field.set(owner, reference);
                }
                restoreContents(reference, contents);
                nested.forEach(FieldValue::restore);
            } catch (IllegalAccessException inaccessible) {
                throw new IllegalStateException(inaccessible);
            }
        }

        private static Object copyOf(Object reference) {
            if (reference instanceof Map<?, ?> map) {
                return new ArrayList<>(map.entrySet().stream().map(entry -> Map.entry(new Holder(entry.getKey()), new Holder(entry.getValue()))).toList());
            }
            if (reference instanceof Collection<?> collection) {
                return new ArrayList<>(collection);
            }
            if (reference != null && reference.getClass().isArray()) {
                int length = Array.getLength(reference);
                Object copy = Array.newInstance(reference.getClass().getComponentType(), length);
                System.arraycopy(reference, 0, copy, 0, length);
                return copy;
            }
            if (reference instanceof AtomicReference<?> atomic) {
                return new Holder(atomic.get());
            }
            if (reference instanceof AtomicInteger atomic) {
                return atomic.get();
            }
            if (reference instanceof AtomicLong atomic) {
                return atomic.get();
            }
            if (reference instanceof AtomicBoolean atomic) {
                return atomic.get();
            }
            return null;
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        private static void restoreContents(Object reference, Object contents) {
            try {
                if (reference instanceof Map map) {
                    List<Map.Entry<Holder, Holder>> entries = (List<Map.Entry<Holder, Holder>>) contents;
                    if (!sameEntries(map, entries)) {
                        map.clear();
                        entries.forEach(entry -> map.put(entry.getKey().value(), entry.getValue().value()));
                    }
                } else if (reference instanceof Collection collection) {
                    List<Object> elements = (List<Object>) contents;
                    if (!sameElements(collection, elements)) {
                        collection.clear();
                        collection.addAll(elements);
                    }
                } else if (reference != null && reference.getClass().isArray()) {
                    System.arraycopy(contents, 0, reference, 0, Array.getLength(reference));
                } else if (reference instanceof AtomicReference atomic) {
                    atomic.set(((Holder) contents).value());
                } else if (reference instanceof AtomicInteger atomic) {
                    atomic.set((Integer) contents);
                } else if (reference instanceof AtomicLong atomic) {
                    atomic.set((Long) contents);
                } else if (reference instanceof AtomicBoolean atomic) {
                    atomic.set((Boolean) contents);
                }
            } catch (UnsupportedOperationException unmodifiable) {
                return;
            }
        }

        private static boolean sameEntries(Map<?, ?> map, List<Map.Entry<Holder, Holder>> entries) {
            if (map.size() != entries.size()) {
                return false;
            }
            for (Map.Entry<Holder, Holder> entry : entries) {
                Object key = entry.getKey().value();
                if (!map.containsKey(key) || map.get(key) != entry.getValue().value()) {
                    return false;
                }
            }
            return true;
        }

        private static boolean sameElements(Collection<?> collection, List<Object> elements) {
            if (collection.size() != elements.size()) {
                return false;
            }
            int index = 0;
            for (Object element : collection) {
                if (element != elements.get(index++)) {
                    return false;
                }
            }
            return true;
        }
    }

    private record Holder(Object value) {
    }
}
