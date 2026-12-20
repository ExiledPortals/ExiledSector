package exiledsector.items.weapon;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class SpecFieldsTest {

    static final Object ANCHOR = new Object();

    private static final class Table {
        private static final Map<String, Object> OTHER_TABLE = new HashMap<>(Map.of("anchor", new Object()));
        private static final Map<String, Object> SPECS_BY_ID = new HashMap<>(Map.of("anchor", ANCHOR));
    }

    @Test
    void findsTheStaticTableThatHoldsTheAnchorUnderItsKey() throws Throwable {
        assertSame(Table.SPECS_BY_ID, SpecFields.staticMapHolding(Table.class, "anchor", ANCHOR));
    }

    @Test
    void findsNothingWhenNoTableHoldsTheAnchor() throws Throwable {
        assertNull(SpecFields.staticMapHolding(Table.class, "anchor", new Object()));
    }
}
