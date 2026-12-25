package exiledsector.skills;

import exiledsector.skills.shiptree.ShipSkillData;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.fail;

class ShipSkillDataCopyTest {

    private static final Set<String> NOT_COPIED_FIELDS = Set.of("revision", "pendingTemplateFreeAllocations", "anchorLinks", "grantLinks", "previewOf",
            "frameworkPoints", "unlockedSections", "hullItemsBySection");

    @Test
    void aFullCopyCarriesEveryFieldInItsOwnCollections() throws IllegalAccessException {
        ShipSkillData original = new ShipSkillData();
        List<Field> copiedFields = copiedFields();
        for (Field field : copiedFields) {
            field.set(original, populatedValue(field));
        }

        ShipSkillData copy = original.fullCopy();

        for (Field field : copiedFields) {
            Object originalValue = field.get(original);
            Object copiedValue = field.get(copy);
            assertEquals(originalValue, copiedValue, field.getName() + " is not copied");
            if (originalValue instanceof Collection<?> || originalValue instanceof Map<?, ?>) {
                assertNotSame(originalValue, copiedValue, field.getName() + " shares its collection with the original");
            }
        }
    }

    @Test
    void aPreviewCopyPointsBackToTheShipItPreviews() {
        ShipSkillData original = new ShipSkillData();

        ShipSkillData preview = original.previewCopy();

        assertSame(original, preview.original());
        assertSame(original, preview.previewCopy().original());
    }

    private static List<Field> copiedFields() {
        List<Field> fields = new ArrayList<>();
        for (Field field : ShipSkillData.class.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers()) && !NOT_COPIED_FIELDS.contains(field.getName())) {
                field.setAccessible(true);
                fields.add(field);
            }
        }
        return fields;
    }

    private static Object populatedValue(Field field) {
        Class<?> type = field.getType();
        String name = field.getName();
        if (type == int.class) {
            return name.length();
        }
        if (type == float.class) {
            return name.length() + 0.5f;
        }
        if (type == boolean.class) {
            return true;
        }
        if (type == String.class) {
            return name + "_value";
        }
        if (type == Set.class) {
            return new LinkedHashSet<>(List.of(name + "_a", name + "_b"));
        }
        if (type == List.class) {
            return new ArrayList<>(List.of(name + "_a", name + "_b"));
        }
        if (type == Map.class) {
            Type valueType = ((ParameterizedType) field.getGenericType()).getActualTypeArguments()[1];
            Map<String, Object> map = new LinkedHashMap<>();
            map.put(name + "_key", valueType == Float.class ? 2.5f : name + "_entry");
            return map;
        }
        return fail("ShipSkillData." + name + " has a type this test cannot fill; add it here and copy it in fullCopy()");
    }
}
