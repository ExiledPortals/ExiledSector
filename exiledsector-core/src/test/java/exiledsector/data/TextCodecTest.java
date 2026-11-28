package exiledsector.data;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TextCodecTest {

    private static List<String> entries(String encoded, String entrySeparator, String valueSeparator, TextCodec.KeyEnd keyEnd) {
        List<String> read = new ArrayList<>();
        TextCodec.forEachEntry(encoded, entrySeparator, valueSeparator, keyEnd, (key, value) -> read.add(key + "->" + value));
        return read;
    }

    @Test
    void mapsAreWrittenInTheirOwnIterationOrder() {
        Map<String, Object> entries = new LinkedHashMap<>();
        entries.put("b", 2);
        entries.put("a", 1.5f);

        assertEquals("b=2;a=1.5", TextCodec.encodeMap(entries, ";", "="));
        assertEquals("a=1.5,b=2", TextCodec.encodeMap(new TreeMap<>(entries), ",", "="));
        assertEquals("", TextCodec.encodeMap(Map.of(), ";", "="));
    }

    @Test
    void entriesWithoutAKeyAreSkippedAndValuesMayBeEmpty() {
        assertEquals(List.of("a->1", "b->", "c->x=y"), entries("a=1;;=2;b=;plain;c=x=y", ";", "=", TextCodec.KeyEnd.FIRST_SEPARATOR));
        assertEquals(List.of(), entries(null, ";", "=", TextCodec.KeyEnd.FIRST_SEPARATOR));
        assertEquals(List.of(), entries("", ";", "=", TextCodec.KeyEnd.FIRST_SEPARATOR));
    }

    @Test
    void theKeyCanEndAtTheLastSeparator() {
        assertEquals(List.of("odd:name->2", "kited->3"), entries("odd:name:2;kited:3", ";", ":", TextCodec.KeyEnd.LAST_SEPARATOR));
    }

    @Test
    void separatorsAreTakenLiterally() {
        assertEquals(List.of("a->1", "b->2"), entries("a.1|b.2", "|", ".", TextCodec.KeyEnd.FIRST_SEPARATOR));
    }
}
