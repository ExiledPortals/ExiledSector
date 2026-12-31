package exiledsector.skills.npc.ship;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

class LoadedHullMeasureTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void theHullsAreMeasuredOnceEvenThoughTheGameHandsOutANewListEveryTime() {
        ShipHullSpecAPI hull = TestHullSpec.hullSpec("eagle").build();
        when(game.settings().getAllShipHullSpecs()).thenAnswer(call -> new ArrayList<>(List.of(hull)));
        AtomicInteger timesMeasured = new AtomicInteger();
        LoadedHullMeasure<Integer> hullCount = new LoadedHullMeasure<>(0, hulls -> {
            timesMeasured.incrementAndGet();
            return hulls.size();
        });

        assertEquals(1, hullCount.current());
        assertEquals(1, hullCount.current());
        assertEquals(1, timesMeasured.get());
    }

    @Test
    void withoutALoadedHullListTheFallbackIsUsedAndNotKept() {
        when(game.settings().getAllShipHullSpecs()).thenReturn(null);
        LoadedHullMeasure<Integer> hullCount = new LoadedHullMeasure<>(-1, List::size);

        assertEquals(-1, hullCount.current());

        when(game.settings().getAllShipHullSpecs()).thenReturn(List.of());

        assertEquals(0, hullCount.current());
    }
}
