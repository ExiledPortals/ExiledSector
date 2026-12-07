package exiledsector.charts.officer.turn;

import exiledsector.charts.atlas.AtlasCell;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class IntentTest {

    @Test
    void everyKindOfIntentRoundTrips() {
        List<Intent> intents = List.of(Intent.expand(1, new AtlasCell(-3, 4)), Intent.push(2, new AtlasCell(5, -1), 7), Intent.challenge(3, 9),
                Intent.defend(4), Intent.hold(5));
        for (Intent intent : intents) {
            assertEquals(intent, Intent.decode(intent.encode()));
        }
    }

    @Test
    void aMalformedIntentDecodesToNothing() {
        assertNull(Intent.decode(null));
        assertNull(Intent.decode(""));
        assertNull(Intent.decode("raid,1,,0"));
        assertNull(Intent.decode("challenge,one,,2"));
        assertNull(Intent.decode("challenge,1,,2,extra"));
        assertEquals(List.of(Intent.defend(4)), OfficerTurn.decodeIntents(List.of("defend,4,,0", "nonsense")));
    }

    @Test
    void everyKindIsFoundByItsId() {
        Arrays.stream(IntentKind.values()).forEach(kind -> assertEquals(kind, IntentKind.fromId(kind.id())));
        assertNull(IntentKind.fromId("raid"));
    }
}
