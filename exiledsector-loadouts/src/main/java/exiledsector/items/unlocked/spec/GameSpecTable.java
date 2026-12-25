package exiledsector.items.unlocked.spec;

import exiledsector.ui.refit.UiReflection;
import exiledsector.ui.refit.UiReflection.DeclaredField;

import java.io.IOException;
import java.net.JarURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

public final class GameSpecTable<S> implements SpecRegistry<S> {

    public static final String TABLE_PACKAGE = "com.fs.starfarer.loading";
    private static final String MAP_TYPE_PREFIX = "java.util.Map<java.lang.String, ";

    public record TableField(DeclaredField field, Class<?> valueType) {
    }

    private final Class<S> apiType;
    private final Supplier<List<S>> knownSpecs;
    private final Function<S, String> idOf;
    private Map<String, Object> specsById;

    public GameSpecTable(Class<S> apiType, Supplier<List<S>> knownSpecs, Function<S, String> idOf) {
        this.apiType = apiType;
        this.knownSpecs = knownSpecs;
        this.idOf = idOf;
    }

    @Override
    public S find(String specId) {
        Object spec = specId == null ? null : specsById().get(specId);
        return apiType.isInstance(spec) ? apiType.cast(spec) : null;
    }

    @Override
    public void put(String specId, S spec) {
        specsById().put(specId, spec);
    }

    private Map<String, Object> specsById() {
        if (specsById == null) {
            specsById = locate();
        }
        return specsById;
    }

    // java:S1181: reading the game's own classes may throw anything; any failure means this game build keeps its specs elsewhere
    @SuppressWarnings("java:S1181")
    private Map<String, Object> locate() {
        List<S> specs = knownSpecs.get();
        if (specs.isEmpty()) {
            throw new IllegalStateException("the game has no " + apiType.getSimpleName() + " to find its table by");
        }
        S anchorSpec = specs.get(0);
        try {
            return tableHolding(tableFields(packageClasses(anchorSpec.getClass(), TABLE_PACKAGE), apiType), idOf.apply(anchorSpec), anchorSpec);
        } catch (Throwable e) {
            throw new IllegalStateException("the game's " + apiType.getSimpleName() + " table could not be read", e);
        }
    }

    public static List<TableField> tableFields(List<Class<?>> candidates, Class<?> apiType) {
        List<TableField> found = new ArrayList<>();
        for (Class<?> candidate : candidates) {
            try {
                for (DeclaredField field : UiReflection.staticFields(candidate)) {
                    Class<?> valueType = Map.class.isAssignableFrom(field.type()) ? valueType(candidate, UiReflection.genericTypeName(field)) : null;
                    if (valueType != null && valueType != Object.class && apiType.isAssignableFrom(valueType)) {
                        found.add(new TableField(field, valueType));
                    }
                }
            } catch (LinkageError | ReflectiveOperationException | RuntimeException e) {
                continue;
            } catch (Throwable e) {
                throw new IllegalStateException("could not read the fields of " + candidate.getName(), e);
            }
        }
        return found;
    }

    private static Class<?> valueType(Class<?> owner, String genericTypeName) throws ClassNotFoundException {
        if (genericTypeName == null || !genericTypeName.startsWith(MAP_TYPE_PREFIX) || !genericTypeName.endsWith(">")) {
            return null;
        }
        String valueTypeName = genericTypeName.substring(MAP_TYPE_PREFIX.length(), genericTypeName.length() - 1).trim();
        if (valueTypeName.contains("<") || valueTypeName.contains(",")) {
            return null;
        }
        return Class.forName(valueTypeName, false, owner.getClassLoader());
    }

    // unchecked: the game's table maps ids to specs of the table's value type, and only such specs are put into it
    @SuppressWarnings("unchecked")
    static Map<String, Object> tableHolding(List<TableField> tableFields, String anchorId, Object anchorSpec) throws Throwable {
        for (TableField tableField : tableFields) {
            if (tableField.valueType().isInstance(anchorSpec) && SpecFields.readStatic(tableField.field()) instanceof Map<?, ?> table
                    && table.get(anchorId) == anchorSpec) {
                return (Map<String, Object>) table;
            }
        }
        throw new IllegalStateException("no static table in " + TABLE_PACKAGE + " holds " + anchorId);
    }

    public static List<Class<?>> packageClasses(Class<?> anchorClass, String packageName) throws IOException {
        CodeSource codeSource = anchorClass.getProtectionDomain().getCodeSource();
        if (codeSource == null || codeSource.getLocation() == null) {
            throw new IOException(anchorClass.getName() + " was not loaded from a jar");
        }
        URLConnection connection = new URL("jar:" + codeSource.getLocation().toExternalForm() + "!/").openConnection();
        if (!(connection instanceof JarURLConnection jarConnection)) {
            throw new IOException(codeSource.getLocation() + " is not a jar");
        }
        String packagePath = packageName.replace('.', '/') + "/";
        List<Class<?>> classes = new ArrayList<>();
        JarFile jar = jarConnection.getJarFile();
        Enumeration<JarEntry> entries = jar.entries();
        while (entries.hasMoreElements()) {
            String entryName = entries.nextElement().getName();
            String className = topLevelClassName(entryName, packagePath);
            if (className != null) {
                try {
                    classes.add(Class.forName(packageName + "." + className, false, anchorClass.getClassLoader()));
                } catch (ClassNotFoundException | LinkageError e) {
                    continue;
                }
            }
        }
        return classes;
    }

    static String topLevelClassName(String entryName, String packagePath) {
        if (!entryName.startsWith(packagePath) || !entryName.endsWith(".class")) {
            return null;
        }
        String className = entryName.substring(packagePath.length(), entryName.length() - ".class".length());
        return className.isEmpty() || className.contains("/") || className.contains("$") ? null : className;
    }
}
