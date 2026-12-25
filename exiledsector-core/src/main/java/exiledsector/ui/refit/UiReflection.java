package exiledsector.ui.refit;

import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class UiReflection {

    private static final Object NONE = new Object();
    private static final MethodHandles.Lookup LOOKUP = MethodHandles.lookup();
    private static final Class<?> METHOD = reflectionClass("Method");
    private static final Class<?> FIELD = reflectionClass("Field");
    private static final MethodHandle GET_METHODS = virtual(Class.class, "getMethods", METHOD.arrayType());
    private static final MethodHandle GET_DECLARED_FIELDS = virtual(Class.class, "getDeclaredFields", FIELD.arrayType());
    private static final MethodHandle METHOD_NAME = virtual(METHOD, "getName", String.class);
    private static final MethodHandle METHOD_PARAMETER_COUNT = virtual(METHOD, "getParameterCount", int.class);
    private static final MethodHandle METHOD_RETURN_TYPE = virtual(METHOD, "getReturnType", Class.class);
    private static final MethodHandle METHOD_PARAMETER_TYPES = virtual(METHOD, "getParameterTypes", Class[].class);
    private static final MethodHandle METHOD_INVOKE = virtual(METHOD, "invoke", Object.class, Object.class, Object[].class);
    private static final MethodHandle FIELD_TYPE = virtual(FIELD, "getType", Class.class);
    private static final MethodHandle FIELD_NAME = virtual(FIELD, "getName", String.class);
    private static final Class<?> TYPE = reflectionClass("Type");
    private static final MethodHandle FIELD_GENERIC_TYPE = virtual(FIELD, "getGenericType", TYPE);
    private static final MethodHandle TYPE_NAME = virtual(TYPE, "getTypeName", String.class);
    private static final MethodHandle METHOD_TRY_SET_ACCESSIBLE = virtual(METHOD, "trySetAccessible", boolean.class);
    private static final MethodHandle FIELD_TRY_SET_ACCESSIBLE = virtual(FIELD, "trySetAccessible", boolean.class);
    private static final MethodHandle FIELD_GET = virtual(FIELD, "get", Object.class, Object.class);
    private static final MethodHandle FIELD_SET_FLOAT = virtual(FIELD, "setFloat", void.class, Object.class, float.class);
    private static final MethodHandle FIELD_MODIFIERS = virtual(FIELD, "getModifiers", int.class);
    private static final MethodHandle METHOD_MODIFIERS = virtual(METHOD, "getModifiers", int.class);
    private static final int STATIC_MODIFIER = 0x0008;
    private static final int FINAL_MODIFIER = 0x0010;
    private static final int TRANSIENT_MODIFIER = 0x0080;

    private static final int MAX_PARAMETER_COUNT = 3;
    private static final Object[] NO_ARGS = new Object[0];
    private static final Map<Class<?>, Map<String, Object[]>> METHODS = new HashMap<>();
    private static final Map<Class<?>, Map<Class<?>, Object>> FIELDS = new HashMap<>();
    private static final Map<Class<?>, Map<String, Object>> FIELDS_BY_NAME = new HashMap<>();
    private static final Map<Class<?>, Map<Class<?>, Object[]>> METHODS_BY_RETURN_TYPE = new HashMap<>();
    private static final Map<Class<?>, Map<String, List<Object>>> FIELDS_WITH_METHOD = new HashMap<>();
    private static final String APP_DRIVER = "com.fs.state.AppDriver";
    private static Class<?> appDriverClass;

    private UiReflection() {
    }

    public static Object currentAppState() throws Throwable {
        if (appDriverClass == null) {
            appDriverClass = Class.forName(APP_DRIVER);
        }
        return call(callStatic(appDriverClass, "getInstance"), "getCurrentState");
    }

    public static List<Object> fieldValuesWithMethod(Object target, String methodName, int parameterCount) throws Throwable {
        if (target == null) return List.of();
        List<Object> values = new ArrayList<>();
        for (Object field : fieldsWithMethod(target.getClass(), methodName, parameterCount)) {
            Object value = FIELD_GET.invoke(field, target);
            if (value != null) values.add(value);
        }
        return values;
    }

    public static Object call(Object target, String name) throws Throwable {
        return call(target, name, NO_ARGS);
    }

    public static Object coreUI(CampaignUIAPI campaignUI) throws Throwable {
        InteractionDialogAPI dialog = campaignUI.getCurrentInteractionDialog();
        Object dialogCore = call(dialog, "getCoreUI");
        return dialogCore != null ? dialogCore : call(campaignUI, "getCore");
    }

    public static <T> T callReturning(Object target, Class<T> returnType, Object... args) throws Throwable {
        if (target == null) return null;
        Object method = methodReturning(target.getClass(), returnType, args.length);
        if (method == NONE) return null;
        Object value = METHOD_INVOKE.invoke(method, target, args);
        return returnType.isInstance(value) ? returnType.cast(value) : null;
    }

    public static Object call(Object target, String name, Object... args) throws Throwable {
        if (target == null) return null;
        Object method = method(target.getClass(), name, args.length);
        return method == NONE ? null : METHOD_INVOKE.invoke(method, target, args);
    }

    public static Object callStatic(Class<?> type, String name, Object... args) throws Throwable {
        Object method = method(type, name, args.length);
        if (method == NONE) {
            throw new NoSuchMethodException(type.getName() + "." + name + " with " + args.length + " parameters");
        }
        return METHOD_INVOKE.invoke(method, (Object) null, args);
    }

    public static Object callOnlyStaticAccepting(Class<?> type, Class<?> returnType, Object... args) throws Throwable {
        Object found = null;
        for (Object candidate : (Object[]) GET_METHODS.invoke(type)) {
            if (((int) METHOD_MODIFIERS.invoke(candidate) & STATIC_MODIFIER) != 0 && returnType.equals(METHOD_RETURN_TYPE.invoke(candidate))
                    && accepts((Class<?>[]) METHOD_PARAMETER_TYPES.invoke(candidate), args)) {
                if (found != null) {
                    throw new IllegalStateException("More than one static method of " + type.getName() + " accepts these arguments");
                }
                found = candidate;
            }
        }
        if (found == null) {
            throw new NoSuchMethodException("No static method of " + type.getName() + " returning " + returnType.getSimpleName()
                    + " accepts these arguments");
        }
        METHOD_TRY_SET_ACCESSIBLE.invoke(found);
        return METHOD_INVOKE.invoke(found, (Object) null, args);
    }

    public static Object callAccepting(Object target, String name, Object... args) throws Throwable {
        for (Object candidate : (Object[]) GET_METHODS.invoke(target.getClass())) {
            if (name.equals(METHOD_NAME.invoke(candidate)) && accepts((Class<?>[]) METHOD_PARAMETER_TYPES.invoke(candidate), args)) {
                METHOD_TRY_SET_ACCESSIBLE.invoke(candidate);
                return METHOD_INVOKE.invoke(candidate, target, args);
            }
        }
        throw new NoSuchMethodException(target.getClass().getName() + "." + name + " accepting these arguments");
    }

    private static boolean accepts(Class<?>[] parameterTypes, Object[] args) {
        if (parameterTypes.length != args.length) return false;
        for (int index = 0; index < args.length; index++) {
            Class<?> parameterType = parameterTypes[index];
            boolean fits = args[index] == null ? !parameterType.isPrimitive()
                    : parameterType.isInstance(args[index]) || parameterType.isPrimitive() && boxed(parameterType).isInstance(args[index]);
            if (!fits) return false;
        }
        return true;
    }

    private static Class<?> boxed(Class<?> primitiveType) {
        if (primitiveType == int.class) return Integer.class;
        if (primitiveType == float.class) return Float.class;
        if (primitiveType == boolean.class) return Boolean.class;
        if (primitiveType == double.class) return Double.class;
        if (primitiveType == long.class) return Long.class;
        return Void.class;
    }

    public static boolean hasMethod(Object target, String name, int parameterCount) throws Throwable {
        return target != null && method(target.getClass(), name, parameterCount) != NONE;
    }

    public static Class<?>[] onlyOverloadParameterTypes(Class<?> type, String name, int parameterCount) throws Throwable {
        Class<?>[] parameterTypes = null;
        for (Object candidate : (Object[]) GET_METHODS.invoke(type)) {
            if (name.equals(METHOD_NAME.invoke(candidate)) && parameterCount == (int) METHOD_PARAMETER_COUNT.invoke(candidate)) {
                if (parameterTypes != null) return null;
                parameterTypes = (Class<?>[]) METHOD_PARAMETER_TYPES.invoke(candidate);
            }
        }
        return parameterTypes;
    }

    public static List<String> noArgMethodNamesReturning(Class<?> type, Class<?> returnType) throws Throwable {
        List<String> names = new ArrayList<>();
        for (Object candidate : (Object[]) GET_METHODS.invoke(type)) {
            if ((int) METHOD_PARAMETER_COUNT.invoke(candidate) == 0 && returnType.isAssignableFrom((Class<?>) METHOD_RETURN_TYPE.invoke(candidate))) {
                names.add((String) METHOD_NAME.invoke(candidate));
            }
        }
        names.sort(null);
        return names;
    }

    public static List<?> children(Object panel) throws Throwable {
        return call(panel, "getChildrenNonCopy") instanceof List<?> children ? children : List.of();
    }

    public static List<CustomPanelAPI> childPanelsWithPlugin(Object panel, Class<?> pluginType) throws Throwable {
        List<CustomPanelAPI> panels = List.of();
        for (Object child : children(panel)) {
            if (child instanceof CustomPanelAPI childPanel && pluginType.isInstance(childPanel.getPlugin())) {
                if (panels.isEmpty()) panels = new ArrayList<>();
                panels.add(childPanel);
            }
        }
        return panels;
    }

    public static Object childWithMethod(Object panel, String name, int parameterCount) throws Throwable {
        for (Object child : children(panel)) {
            if (hasMethod(child, name, parameterCount)) {
                return child;
            }
        }
        return null;
    }

    public static <T> T fieldOfType(Object target, Class<T> type) throws Throwable {
        if (target == null) return null;
        Object field = field(target.getClass(), type);
        if (field == NONE) return null;
        Object value = FIELD_GET.invoke(field, target);
        return type.isInstance(value) ? type.cast(value) : null;
    }

    public static <T> T fieldNamed(Object target, String name, Class<T> type) throws Throwable {
        if (target == null) return null;
        Object field = namedField(target.getClass(), name);
        if (field == NONE) return null;
        Object value = FIELD_GET.invoke(field, target);
        return type.isInstance(value) ? type.cast(value) : null;
    }

    public record DeclaredField(Class<?> owner, String name, Class<?> type, int modifiers) {

        public boolean isStatic() {
            return (modifiers & STATIC_MODIFIER) != 0;
        }

        public boolean isFinal() {
            return (modifiers & FINAL_MODIFIER) != 0;
        }

        public boolean isTransient() {
            return (modifiers & TRANSIENT_MODIFIER) != 0;
        }
    }

    public static List<DeclaredField> instanceFields(Class<?> type) throws Throwable {
        List<DeclaredField> fields = new ArrayList<>();
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            for (Object candidate : (Object[]) GET_DECLARED_FIELDS.invoke(current)) {
                int modifiers = (int) FIELD_MODIFIERS.invoke(candidate);
                if ((modifiers & STATIC_MODIFIER) == 0) {
                    fields.add(new DeclaredField(current, (String) FIELD_NAME.invoke(candidate), (Class<?>) FIELD_TYPE.invoke(candidate), modifiers));
                }
            }
        }
        return fields;
    }

    public static List<DeclaredField> staticFields(Class<?> type) throws Throwable {
        List<DeclaredField> fields = new ArrayList<>();
        for (Object candidate : (Object[]) GET_DECLARED_FIELDS.invoke(type)) {
            int modifiers = (int) FIELD_MODIFIERS.invoke(candidate);
            if ((modifiers & STATIC_MODIFIER) != 0) {
                fields.add(new DeclaredField(type, (String) FIELD_NAME.invoke(candidate), (Class<?>) FIELD_TYPE.invoke(candidate), modifiers));
            }
        }
        return fields;
    }

    public static MethodHandle getter(DeclaredField field) throws IllegalAccessException, NoSuchFieldException {
        MethodHandles.Lookup ownerLookup = MethodHandles.privateLookupIn(field.owner(), MethodHandles.lookup());
        return field.isStatic() ? ownerLookup.findStaticGetter(field.owner(), field.name(), field.type())
                : ownerLookup.findGetter(field.owner(), field.name(), field.type());
    }

    public static MethodHandle setter(DeclaredField field) throws IllegalAccessException, NoSuchFieldException {
        MethodHandles.Lookup ownerLookup = MethodHandles.privateLookupIn(field.owner(), MethodHandles.lookup());
        return field.isStatic() ? ownerLookup.findStaticSetter(field.owner(), field.name(), field.type())
                : ownerLookup.findSetter(field.owner(), field.name(), field.type());
    }

    public static String genericTypeName(DeclaredField field) throws Throwable {
        for (Object candidate : (Object[]) GET_DECLARED_FIELDS.invoke(field.owner())) {
            if (field.name().equals(FIELD_NAME.invoke(candidate))) {
                return (String) TYPE_NAME.invoke(FIELD_GENERIC_TYPE.invoke(candidate));
            }
        }
        throw new NoSuchFieldException(field.owner().getName() + "." + field.name());
    }

    static float[] declaredFloats(Object target) throws Throwable {
        if (target == null) return new float[0];
        List<Float> values = new ArrayList<>();
        for (Object candidate : (Object[]) GET_DECLARED_FIELDS.invoke(target.getClass())) {
            if (FIELD_TYPE.invoke(candidate) == float.class && ((int) FIELD_MODIFIERS.invoke(candidate) & STATIC_MODIFIER) == 0
                    && (boolean) FIELD_TRY_SET_ACCESSIBLE.invoke(candidate)
                    && FIELD_GET.invoke(candidate, target) instanceof Float value) {
                values.add(value);
            }
        }
        float[] floats = new float[values.size()];
        for (int index = 0; index < floats.length; index++) {
            floats[index] = values.get(index);
        }
        return floats;
    }

    public static boolean replaceFirstDeclaredFloat(Object target, Class<?> declaringType, float currentValue, float newValue) throws Throwable {
        if (target == null || !declaringType.isInstance(target)) return false;
        for (Object candidate : (Object[]) GET_DECLARED_FIELDS.invoke(declaringType)) {
            if (FIELD_TYPE.invoke(candidate) == float.class && ((int) FIELD_MODIFIERS.invoke(candidate) & (STATIC_MODIFIER | FINAL_MODIFIER)) == 0
                    && (boolean) FIELD_TRY_SET_ACCESSIBLE.invoke(candidate)
                    && FIELD_GET.invoke(candidate, target) instanceof Float value && value == currentValue) {
                FIELD_SET_FLOAT.invoke(candidate, target, newValue);
                return true;
            }
        }
        return false;
    }

    private static Object method(Class<?> type, String name, int parameterCount) throws Throwable {
        if (parameterCount > MAX_PARAMETER_COUNT) {
            throw new IllegalArgumentException("Only methods with up to " + MAX_PARAMETER_COUNT + " parameters are supported: " + name);
        }
        Object[] byParameterCount = METHODS.computeIfAbsent(type, key -> new HashMap<>())
                .computeIfAbsent(name, key -> new Object[MAX_PARAMETER_COUNT + 1]);
        Object cached = byParameterCount[parameterCount];
        if (cached != null) return cached;
        Object found = NONE;
        for (Object candidate : (Object[]) GET_METHODS.invoke(type)) {
            if (name.equals(METHOD_NAME.invoke(candidate)) && parameterCount == (int) METHOD_PARAMETER_COUNT.invoke(candidate)) {
                METHOD_TRY_SET_ACCESSIBLE.invoke(candidate);
                found = candidate;
                break;
            }
        }
        byParameterCount[parameterCount] = found;
        return found;
    }

    private static Object methodReturning(Class<?> type, Class<?> returnType, int parameterCount) throws Throwable {
        if (parameterCount > MAX_PARAMETER_COUNT) {
            throw new IllegalArgumentException("Only methods with up to " + MAX_PARAMETER_COUNT + " parameters are supported");
        }
        Object[] byParameterCount = METHODS_BY_RETURN_TYPE.computeIfAbsent(type, key -> new HashMap<>())
                .computeIfAbsent(returnType, key -> new Object[MAX_PARAMETER_COUNT + 1]);
        Object cached = byParameterCount[parameterCount];
        if (cached != null) return cached;
        Object found = NONE;
        for (Object candidate : (Object[]) GET_METHODS.invoke(type)) {
            if (parameterCount == (int) METHOD_PARAMETER_COUNT.invoke(candidate)
                    && returnType.isAssignableFrom((Class<?>) METHOD_RETURN_TYPE.invoke(candidate))) {
                METHOD_TRY_SET_ACCESSIBLE.invoke(candidate);
                found = candidate;
                break;
            }
        }
        byParameterCount[parameterCount] = found;
        return found;
    }

    private static Object field(Class<?> type, Class<?> valueType) throws Throwable {
        Map<Class<?>, Object> byType = FIELDS.computeIfAbsent(type, key -> new HashMap<>());
        Object cached = byType.get(valueType);
        if (cached != null) return cached;
        Object found = NONE;
        for (Class<?> current = type; current != null && found == NONE; current = current.getSuperclass()) {
            for (Object candidate : (Object[]) GET_DECLARED_FIELDS.invoke(current)) {
                if (valueType.isAssignableFrom((Class<?>) FIELD_TYPE.invoke(candidate))) {
                    boolean accessible = (boolean) FIELD_TRY_SET_ACCESSIBLE.invoke(candidate);
                    found = accessible ? candidate : NONE;
                    break;
                }
            }
        }
        byType.put(valueType, found);
        return found;
    }

    private static List<Object> fieldsWithMethod(Class<?> type, String methodName, int parameterCount) throws Throwable {
        Map<String, List<Object>> byMethod = FIELDS_WITH_METHOD.computeIfAbsent(type, key -> new HashMap<>());
        String methodKey = methodName + "/" + parameterCount;
        List<Object> cached = byMethod.get(methodKey);
        if (cached != null) return cached;
        List<Object> found = new ArrayList<>();
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            for (Object candidate : (Object[]) GET_DECLARED_FIELDS.invoke(current)) {
                Class<?> fieldType = (Class<?>) FIELD_TYPE.invoke(candidate);
                if (((int) FIELD_MODIFIERS.invoke(candidate) & STATIC_MODIFIER) == 0 && !fieldType.isPrimitive()
                        && method(fieldType, methodName, parameterCount) != NONE && (boolean) FIELD_TRY_SET_ACCESSIBLE.invoke(candidate)) {
                    found.add(candidate);
                }
            }
        }
        byMethod.put(methodKey, found);
        return found;
    }

    private static Object namedField(Class<?> type, String name) throws Throwable {
        Map<String, Object> byName = FIELDS_BY_NAME.computeIfAbsent(type, key -> new HashMap<>());
        Object cached = byName.get(name);
        if (cached != null) return cached;
        Object found = NONE;
        for (Class<?> current = type; current != null && found == NONE; current = current.getSuperclass()) {
            for (Object candidate : (Object[]) GET_DECLARED_FIELDS.invoke(current)) {
                if (name.equals(FIELD_NAME.invoke(candidate))) {
                    boolean accessible = (boolean) FIELD_TRY_SET_ACCESSIBLE.invoke(candidate);
                    found = accessible ? candidate : NONE;
                    break;
                }
            }
        }
        byName.put(name, found);
        return found;
    }

    private static Class<?> reflectionClass(String simpleName) {
        try {
            return Class.forName("java.lang.reflect." + simpleName, false, Class.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    private static MethodHandle virtual(Class<?> owner, String name, Class<?> returnType, Class<?>... parameterTypes) {
        try {
            return LOOKUP.findVirtual(owner, name, MethodType.methodType(returnType, parameterTypes));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
