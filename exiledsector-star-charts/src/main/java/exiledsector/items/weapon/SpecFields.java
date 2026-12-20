package exiledsector.items.weapon;

import exiledsector.ui.refit.UiReflection;
import exiledsector.ui.refit.UiReflection.DeclaredField;

import java.lang.invoke.MethodHandles;
import java.util.Map;

final class SpecFields {

    private SpecFields() {
    }

    static Object read(Object owner, DeclaredField field) throws Throwable {
        return lookup(field.owner()).findGetter(field.owner(), field.name(), field.type()).invoke(owner);
    }

    static void write(Object owner, DeclaredField field, Object value) throws Throwable {
        lookup(field.owner()).findSetter(field.owner(), field.name(), field.type()).invoke(owner, value);
    }

    static int replaceIdentical(Object owner, Object current, Object replacement) throws Throwable {
        int replacedCount = 0;
        for (DeclaredField field : UiReflection.instanceFields(owner.getClass())) {
            if (!field.type().isPrimitive() && read(owner, field) == current) {
                write(owner, field, replacement);
                replacedCount++;
            }
        }
        return replacedCount;
    }

    static Object staticMapHolding(Class<?> owner, Object key, Object value) throws Throwable {
        for (DeclaredField field : UiReflection.staticFields(owner)) {
            if (Map.class.isAssignableFrom(field.type())) {
                Object candidate = lookup(owner).findStaticGetter(owner, field.name(), field.type()).invoke();
                if (candidate instanceof Map<?, ?> map && map.get(key) == value) {
                    return map;
                }
            }
        }
        return null;
    }

    private static MethodHandles.Lookup lookup(Class<?> owner) throws IllegalAccessException {
        return MethodHandles.privateLookupIn(owner, MethodHandles.lookup());
    }
}
