package exiledsector;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SoundPlayerAPI;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class ModSoundsTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private final SoundPlayerAPI player = mock(SoundPlayerAPI.class);

    @BeforeEach
    void setUp() {
        game.global().when(Global::getSoundPlayer).thenReturn(player);
    }

    @Test
    void soundsPlayByDefault() {
        Vector2f location = new Vector2f(1f, 2f);
        Vector2f velocity = new Vector2f();

        ModSounds.playUi("ui_button_pressed");
        ModSounds.playAt("fighter_takeoff", 0.5f, location, velocity);

        verify(player).playUISound("ui_button_pressed", 1f, 1f);
        verify(player).playSound("fighter_takeoff", 1f, 0.5f, location, velocity);
        assertEquals("tachyon_lance_emp_impact", ModSounds.orSilent("tachyon_lance_emp_impact"));
    }

    @Test
    void turningSoundsOffSilencesUiWorldAndArcSounds() {
        game.luna().set(ModSounds.ENABLED_FIELD_ID, false);
        ModSounds.reloadSettings();

        ModSounds.playUi("ui_button_pressed");
        ModSounds.playAt("fighter_takeoff", 1f, new Vector2f(), new Vector2f());

        verify(player, never()).playUISound(anyString(), anyFloat(), anyFloat());
        verify(player, never()).playSound(anyString(), anyFloat(), anyFloat(), any(), any());
        assertNull(ModSounds.orSilent("tachyon_lance_emp_impact"));
    }

    @Test
    void nothingPlaysWithoutASoundPlayer() {
        game.global().when(Global::getSoundPlayer).thenReturn(null);

        ModSounds.playUi("ui_button_pressed");
        ModSounds.playAt("fighter_takeoff", 1f, new Vector2f(), new Vector2f());

        verify(player, never()).playUISound(anyString(), anyFloat(), anyFloat());
    }

    @Test
    void reloadingReadsTheLunaLibSwitchAndFallsBackToOnWhenItIsUnset() {
        game.luna().set(ModSounds.ENABLED_FIELD_ID, false);
        ModSounds.reloadSettings();
        assertNull(ModSounds.orSilent("tachyon_lance_emp_impact"));

        game.luna().set(ModSounds.ENABLED_FIELD_ID, null);
        ModSounds.reloadSettings();
        assertEquals("tachyon_lance_emp_impact", ModSounds.orSilent("tachyon_lance_emp_impact"));
    }
}
