package exiledsector.ui;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SoundPlayerAPI;
import exiledsector.ModSounds;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class SkillTreeSoundsTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private final SoundPlayerAPI player = mock(SoundPlayerAPI.class);

    @BeforeEach
    void setUp() {
        game.global().when(Global::getSoundPlayer).thenReturn(player);
    }

    @Test
    void biggerNodeSizesPlayAHigherTierOfTheVanillaSkillSound() {
        SkillTreeSounds.allocated(SkillTreeSounds.NodeSize.SMALL);
        SkillTreeSounds.resetForTests();
        SkillTreeSounds.allocated(SkillTreeSounds.NodeSize.MEDIUM);
        SkillTreeSounds.resetForTests();
        SkillTreeSounds.allocated(SkillTreeSounds.NodeSize.LARGE);

        verify(player).playUISound(SkillTreeSounds.ALLOCATE_SMALL, 1f, 1f);
        verify(player).playUISound(SkillTreeSounds.ALLOCATE_MEDIUM, 1f, 1f);
        verify(player).playUISound(SkillTreeSounds.ALLOCATE_LARGE, 1f, 1f);
    }

    @Test
    void aBurstOfNodeChangesFromAutoAllocateOrRespecPlaysOnlyOneSound() {
        for (int i = 0; i < 20; i++) {
            SkillTreeSounds.allocated(SkillTreeSounds.NodeSize.SMALL);
            SkillTreeSounds.deallocated();
        }

        verify(player, times(1)).playUISound(anyString(), eq(1f), eq(1f));
    }

    @Test
    void mapStorageAndSocketSoundsAreNotThrottled() {
        SkillTreeSounds.hyperspaceOut();
        SkillTreeSounds.hyperspaceIn();
        SkillTreeSounds.wormholeJumped();
        SkillTreeSounds.panelOpened();
        SkillTreeSounds.socketed();
        SkillTreeSounds.socketed();

        verify(player).playUISound(SkillTreeSounds.HYPERSPACE_OUT, 1f, 1f);
        verify(player).playUISound(SkillTreeSounds.HYPERSPACE_IN, 1f, 1f);
        verify(player).playUISound(SkillTreeSounds.WORMHOLE_JUMP, 1f, 1f);
        verify(player).playUISound(SkillTreeSounds.PANEL_OPEN, 1f, 1f);
        verify(player, times(2)).playUISound(SkillTreeSounds.SOCKET, 1f, 1f);
    }

    @Test
    void nothingPlaysWithoutASoundPlayer() {
        game.global().when(Global::getSoundPlayer).thenReturn(null);

        SkillTreeSounds.socketed();

        verify(player, never()).playUISound(anyString(), eq(1f), eq(1f));
    }

    @Test
    void turningSkillTreeSoundsOffInLunaLibSilencesEverySound() {
        ModSounds.setEnabledForTests(false);

        SkillTreeSounds.allocated(SkillTreeSounds.NodeSize.LARGE);
        SkillTreeSounds.refused();
        SkillTreeSounds.hyperspaceOut();
        SkillTreeSounds.socketed();
        SkillTreeSounds.crafted();
        SkillTreeSounds.play("ui_button_pressed");

        verify(player, never()).playUISound(anyString(), eq(1f), eq(1f));
    }
}
