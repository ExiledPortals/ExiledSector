package exiledsector;

import exiledsector.testkit.TestGame;
import lunalib.lunaSettings.LunaSettings;
import lunalib.lunaSettings.LunaSettingsListener;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.ArgumentMatchers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModSettingsListenerTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private final AtomicInteger reloads = new AtomicInteger();

    @Test
    void onlyThisModsSettingChangesRunTheReloads() {
        ModSettingsListener.onReload(ModSettingsListenerTest.class, reloads::incrementAndGet);
        ModSettingsListener listener = new ModSettingsListener();

        listener.settingsChanged("someOtherMod");
        listener.settingsChanged(ExiledSector.MOD_ID);

        assertEquals(1, reloads.get());
    }

    @Test
    void anOwnerRegisteredTwiceReloadsOnceAndOneListenerIsAdded() {
        MockedStatic<LunaSettings> luna = game.luna().mock();
        luna.when(() -> LunaSettings.hasSettingsListenerOfClass(ModSettingsListener.class)).thenReturn(false, true);

        ModSettingsListener.onReload(ModSettingsListenerTest.class, reloads::incrementAndGet);
        ModSettingsListener.onReload(ModSettingsListenerTest.class, reloads::incrementAndGet);

        luna.verify(() -> LunaSettings.addSettingsListener(ArgumentMatchers.any(LunaSettingsListener.class)), Mockito.times(1));
        new ModSettingsListener().settingsChanged(ExiledSector.MOD_ID);

        assertEquals(1, reloads.get());
    }
}
