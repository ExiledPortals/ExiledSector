package exiledsector.ui.refit;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UiReflectionFieldHandleTest {

    static final class Holder {

        private static final String SHARED_LABEL = "shared";

        private String label = "first";
    }

    private static UiReflection.DeclaredField fieldNamed(List<UiReflection.DeclaredField> fields, String name) {
        return fields.stream().filter(field -> field.name().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void privateInstanceFieldsCanBeReadAndWritten() throws Throwable {
        Holder holder = new Holder();
        UiReflection.DeclaredField labelField = fieldNamed(UiReflection.instanceFields(Holder.class), "label");

        UiReflection.setter(labelField).invoke(holder, "second");

        assertEquals("second", holder.label);
        assertEquals("second", UiReflection.getter(labelField).invoke(holder));
    }

    @Test
    void privateStaticFieldsAreReadWithoutAnOwner() throws Throwable {
        UiReflection.DeclaredField sharedField = fieldNamed(UiReflection.staticFields(Holder.class), "SHARED_LABEL");

        assertEquals(Holder.SHARED_LABEL, UiReflection.getter(sharedField).invoke());
    }
}
