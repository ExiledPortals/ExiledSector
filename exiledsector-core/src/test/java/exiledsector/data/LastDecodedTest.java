package exiledsector.data;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class LastDecodedTest {

    @Test
    void theSameInputIsDecodedOnceAndANewInputDecodesAgain() {
        AtomicInteger decodes = new AtomicInteger();
        LastDecoded<String, StringBuilder> cache = new LastDecoded<>(input -> {
            decodes.incrementAndGet();
            return new StringBuilder(String.valueOf(input));
        });

        StringBuilder first = cache.decoded("a");
        assertSame(first, cache.decoded("a"));
        assertEquals("b", cache.decoded("b").toString());
        assertEquals("a", cache.decoded("a").toString());
        assertEquals(3, decodes.get());
    }

    @Test
    void aNullInputIsDecodedAndCachedToo() {
        AtomicInteger decodes = new AtomicInteger();
        LastDecoded<String, String> cache = new LastDecoded<>(input -> {
            decodes.incrementAndGet();
            return "none";
        });

        assertEquals("none", cache.decoded(null));
        assertEquals("none", cache.decoded(null));
        assertEquals(1, decodes.get());
    }
}
