package exiledsector.data;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

public final class EnumKeys {

    private EnumKeys() {
    }

    public static String key(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    public static <E extends Enum<E>> List<String> keys(Class<E> type) {
        return Arrays.stream(type.getEnumConstants()).map(EnumKeys::key).toList();
    }

    public static <E extends Enum<E>> E byId(E[] values, Function<E, String> idOf, String id) {
        for (E value : values) {
            if (idOf.apply(value).equals(id)) {
                return value;
            }
        }
        return null;
    }

    public static <E extends Enum<E>> Map<String, E> index(E[] values, Function<E, String> idOf) {
        Map<String, E> valuesById = new LinkedHashMap<>();
        for (E value : values) {
            valuesById.putIfAbsent(idOf.apply(value), value);
        }
        return Collections.unmodifiableMap(valuesById);
    }

    public static <E extends Enum<E>> E parse(Class<E> type, String text) {
        if (text == null) {
            return null;
        }
        String wanted = text.trim();
        for (E value : type.getEnumConstants()) {
            if (value.name().equalsIgnoreCase(wanted)) {
                return value;
            }
        }
        return null;
    }

    public static <E extends Enum<E>> E parseOr(Class<E> type, String text, E blankOrUnknown) {
        E parsed = parse(type, text);
        return parsed == null ? blankOrUnknown : parsed;
    }
}
