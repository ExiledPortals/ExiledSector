package exiledsector.items.unlocked;

import exiledsector.ui.refit.UiReflection;
import exiledsector.ui.refit.UiReflection.DeclaredField;

import java.lang.invoke.MethodHandles;

public final class SpecFields {

    private SpecFields() {
    }

    public static Object read(Object owner, DeclaredField field) throws Throwable {
        return lookup(field.owner()).findGetter(field.owner(), field.name(), field.type()).invoke(owner);
    }

    public static void write(Object owner, DeclaredField field, Object value) throws Throwable {
        lookup(field.owner()).findSetter(field.owner(), field.name(), field.type()).invoke(owner, value);
    }

    public static Object readStatic(DeclaredField field) throws Throwable {
        return lookup(field.owner()).findStaticGetter(field.owner(), field.name(), field.type()).invoke();
    }

    public static int replaceIdentical(Object owner, Object current, Object replacement) throws Throwable {
        int replacedCount = 0;
        for (DeclaredField field : UiReflection.instanceFields(owner.getClass())) {
            if (!field.type().isPrimitive() && read(owner, field) == current) {
                write(owner, field, replacement);
                replacedCount++;
            }
        }
        return replacedCount;
    }

    private static MethodHandles.Lookup lookup(Class<?> owner) throws IllegalAccessException {
        return MethodHandles.privateLookupIn(owner, MethodHandles.lookup());
    }
}
