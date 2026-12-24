package exiledsector.ui.refit;

import exiledsector.items.unlocked.UnlockedItemsSettings;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;

class TooltipWatcherTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void theUnlockedDresserRunsBeforeTheDamageSplitWhileLoadoutsIsOn() {
        UnlockedItemsSettings.SWITCH.setForTests(true);

        List<TooltipDresser> dressers = new TooltipWatcher().dressers();

        assertEquals(2, dressers.size());
        assertInstanceOf(UnlockedTooltipDresser.class, dressers.get(0));
        assertSame(DamageSplitDresser.INSTANCE, dressers.get(1));
    }

    @Test
    void onlyTheDamageSplitDresserRunsWhileLoadoutsIsOff() {
        UnlockedItemsSettings.SWITCH.setForTests(false);

        assertEquals(List.of(DamageSplitDresser.INSTANCE), new TooltipWatcher().dressers());
    }
}
