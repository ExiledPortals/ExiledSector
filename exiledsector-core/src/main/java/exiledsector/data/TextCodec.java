package exiledsector.data;

import java.util.Map;
import java.util.StringJoiner;
import java.util.function.BiConsumer;
import java.util.regex.Pattern;

public final class TextCodec {

    public enum KeyEnd {
        FIRST_SEPARATOR,
        LAST_SEPARATOR
    }

    private TextCodec() {
    }

    public static String encodeFlag(boolean value) {
        return value ? "1" : "0";
    }

    public static boolean decodeFlag(String text) {
        return "1".equals(text);
    }

    public static String encodeMap(Map<String, ?> entries, String entrySeparator, String valueSeparator) {
        StringJoiner encoded = new StringJoiner(entrySeparator);
        entries.forEach((key, value) -> encoded.add(key + valueSeparator + value));
        return encoded.toString();
    }

    public static void forEachEntry(String encoded, String entrySeparator, String valueSeparator, KeyEnd keyEnd,
                                    BiConsumer<String, String> entryAction) {
        if (encoded == null || encoded.isEmpty()) {
            return;
        }
        for (String entry : encoded.split(Pattern.quote(entrySeparator))) {
            int separator = keyEnd == KeyEnd.LAST_SEPARATOR ? entry.lastIndexOf(valueSeparator) : entry.indexOf(valueSeparator);
            if (separator > 0) {
                entryAction.accept(entry.substring(0, separator), entry.substring(separator + valueSeparator.length()));
            }
        }
    }
}
