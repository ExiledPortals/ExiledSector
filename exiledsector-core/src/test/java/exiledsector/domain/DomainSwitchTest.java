package exiledsector.domain;

import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DomainSwitchTest {

    private static final String FIELD_ID = "exiledSector_testDomainEnabled";

    @RegisterExtension
    final TestGame game = new TestGame();

    private final AtomicInteger switches = new AtomicInteger();
    private final DomainSwitch domainSwitch = new DomainSwitch(FIELD_ID, true, switches::incrementAndGet);

    @Test
    void itStartsAtItsDefaultAndKeepsItWhileTheSettingIsUnset() {
        assertTrue(domainSwitch.on());

        game.luna().set(FIELD_ID, null);
        domainSwitch.reload();

        assertTrue(domainSwitch.on());
        assertEquals(0, switches.get());
    }

    @Test
    void theCallbackRunsOnlyWhenTheSettingChanges() {
        game.luna().set(FIELD_ID, false);
        domainSwitch.reload();
        domainSwitch.reload();

        assertFalse(domainSwitch.on());
        assertEquals(1, switches.get());

        game.luna().set(FIELD_ID, true);
        domainSwitch.reload();

        assertTrue(domainSwitch.on());
        assertEquals(2, switches.get());
    }

    @Test
    void theTestSetterChangesItWithoutTheCallback() {
        domainSwitch.setForTests(false);

        assertFalse(domainSwitch.on());
        assertEquals(0, switches.get());
    }
}
