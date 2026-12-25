package exiledsector.items.unlocked.spec;

import exiledsector.ui.refit.UiReflection;
import exiledsector.ui.refit.UiReflection.DeclaredField;

public final class SpecFields {

    private SpecFields() {
    }

    public static Object read(Object owner, DeclaredField field) throws Throwable {
        return UiReflection.getter(field).invoke(owner);
    }

    public static void write(Object owner, DeclaredField field, Object value) throws Throwable {
        UiReflection.setter(field).invoke(owner, value);
    }

    public static Object readStatic(DeclaredField field) throws Throwable {
        return UiReflection.getter(field).invoke();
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
}
