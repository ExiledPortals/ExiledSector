package exiledsector.compat;

import exiledsector.ExiledSectorModPlugin;
import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import exiledsector.ProjectFiles;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.dark.shaders.distortion.WaveDistortion;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.Mockito;

import java.awt.Color;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GraphicsLibCompatTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private Map<String, Object> inCombat() {
        game.settings();
        game.global().when(Global::getCurrentState).thenReturn(GameState.COMBAT);
        return game.engine().getCustomData();
    }

    @Test
    void onlyTheBridgeClassTouchesGraphicsLibTypesAndTheCompatCheckOnlyNamesThem() throws IOException {
        List<String> mentioning = ProjectFiles.mainSources().values().stream()
                .filter(path -> read(path).contains("org.dark."))
                .map(path -> path.getFileName().toString())
                .sorted()
                .toList();
        assertEquals(List.of("GraphicsLibCompat.java", "GraphicsLibGlow.java"), mentioning);
        String compat = read(ProjectFiles.mainSource("exiledsector/compat/GraphicsLibCompat.java"));
        assertFalse(compat.contains("import org.dark."));
        assertFalse(compat.lines().anyMatch(line -> line.contains("org.dark.") && !line.contains("\"org.dark.")));
    }

    private static String read(Path source) {
        try {
            return Files.readString(source);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void graphicsLibIsCheckedAtStartupButNeverRequired() throws IOException {
        assertTrue(ExiledSectorModPlugin.compatTargets().contains(GraphicsLibCompat.TARGET));
        assertFalse(Files.readString(Path.of("mod_info.json")).contains(GraphicsLibCompat.MOD_ID));
        assertTrue(Files.exists(Path.of(ExiledSectorModPlugin.LIGHT_DATA_PATH)));
    }

    @Test
    void everyGraphicsLibMethodWeCallIsInTheTestedVersionAndARenamedOneIsReported() {
        ClassLoader loader = GraphicsLibCompatTest.class.getClassLoader();
        assertEquals(List.of(), GraphicsLibCompat.missingFrom(GraphicsLibCompat.USED_METHODS, loader));

        List<String> missing = GraphicsLibCompat.missingFrom(List.of(
                ApiMember.staticMethod("org.dark.shaders.light.LightShader", "addLightRenamed", "void", "org.dark.shaders.light.LightAPI"),
                ApiMember.instanceMethod("org.dark.shaders.gone.Shader", "isEnabled", "boolean")), loader);
        assertEquals(2, missing.size());
        assertTrue(missing.get(0).startsWith("org.dark.shaders.light.LightShader.addLightRenamed"));
    }

    @Test
    void aGraphicsLibErrorMidBattleTurnsOurEffectsOffInsteadOfReachingCombatCode() {
        CombatGlow.Renderer broken = mock(CombatGlow.Renderer.class);
        when(broken.lightsOn()).thenReturn(true);
        when(broken.distortionOn()).thenReturn(true);
        Mockito.doThrow(new NoSuchMethodError("addLight")).when(broken)
                .flash(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.anyFloat(), Mockito.anyFloat(), Mockito.anyFloat());
        inCombat().put(CombatGlow.CUSTOM_DATA_KEY, new CombatGlow.Battle(broken));

        CombatGlow.flash(new Vector2f(), null, Color.WHITE, 100f, 1f, 1f);
        CombatGlow.flash(new Vector2f(), null, Color.WHITE, 100f, 1f, 1f);
        CombatGlow.ripple(new Vector2f(), new Vector2f(), 100f, 10f, 1f, false);

        verify(broken, times(1)).flash(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.anyFloat(), Mockito.anyFloat(), Mockito.anyFloat());
        verify(broken, Mockito.never()).ripple(Mockito.any(), Mockito.any(), Mockito.anyFloat(), Mockito.anyFloat(), Mockito.anyFloat(),
                Mockito.anyBoolean());
    }

    @Test
    void lightSlotsRunOutAndComeBackOnceTheirLightsHaveFaded() {
        TimedSlots slots = new TimedSlots(2);

        assertTrue(slots.claim(0f, 1f));
        assertTrue(slots.claim(0.1f, 0.5f));
        assertFalse(slots.claim(0.2f, 1f));
        assertTrue(slots.claim(0.6f, 1f));
        assertFalse(slots.claim(0.9f, 1f));
        assertTrue(slots.claim(1f, 1f));
    }

    @Test
    void outsideCombatEveryEffectQuietlyDoesNothing() {
        CombatGlow.flash(new Vector2f(), null, Color.WHITE, 100f, 1f, 1f);
        CombatGlow.arc(new Vector2f(), new Vector2f(10f, 0f), Color.WHITE, 100f, 1f, 1f);
        CombatGlow.ripple(new Vector2f(), new Vector2f(), 100f, 10f, 1f, false);

        assertSame(CombatGlow.Lens.NONE, CombatGlow.lens(new Vector2f(), 100f, 10f));
    }

    @Test
    void withoutGraphicsLibEachBattleChecksForItOnceAndThenSkipsEveryEffect() {
        inCombat();

        for (int hit = 0; hit < 5; hit++) {
            CombatGlow.flash(new Vector2f(), null, Color.WHITE, 100f, 1f, 1f);
            CombatGlow.ripple(new Vector2f(), new Vector2f(), 100f, 10f, 1f, true);
        }

        assertSame(CombatGlow.Lens.NONE, CombatGlow.lens(new Vector2f(), 100f, 10f));
        verify(game.modManager(), times(1)).isModEnabled(GraphicsLibCompat.MOD_ID);
        verify(game.engine(), Mockito.never()).getViewport();
    }

    @Test
    void aLensWhoseGraphicsLibCallsFailTurnsGraphicsLibOffAndFadesItselfOut() {
        WaveDistortion wave = mock(WaveDistortion.class);
        Mockito.doThrow(new NoSuchMethodError("setLocation")).when(wave).setLocation(Mockito.any());
        GraphicsLibGlow.WaveLens lens = new GraphicsLibGlow.WaveLens(wave);

        lens.update(new Vector2f(), 100f, 1f);
        lens.update(new Vector2f(), 100f, 1f);
        lens.fadeOut(1f);

        assertTrue(GraphicsLibCompat.isBridgeBroken());
        verify(wave, times(1)).setLocation(Mockito.any());
        verify(wave, times(1)).fadeOutIntensity(Mockito.anyFloat());
    }

    @Test
    void aLensFadesOutInsteadOfFreezingOnceAnotherCallBrokeTheBridge() {
        WaveDistortion wave = mock(WaveDistortion.class);
        GraphicsLibGlow.WaveLens lens = new GraphicsLibGlow.WaveLens(wave);
        GraphicsLibCompat.reportBroken(new NoSuchMethodError("addLight"));

        lens.update(new Vector2f(), 100f, 1f);
        lens.fadeOut(1f);

        verify(wave, Mockito.never()).setLocation(Mockito.any());
        verify(wave, times(1)).fadeOutIntensity(Mockito.anyFloat());
    }

    @Test
    void aBurstFlashesAndRipplesScaledByItsRadius() {
        CombatGlow.Renderer renderer = mock(CombatGlow.Renderer.class);
        when(renderer.lightsOn()).thenReturn(true);
        when(renderer.distortionOn()).thenReturn(true);
        inCombat().put(CombatGlow.CUSTOM_DATA_KEY, new CombatGlow.Battle(renderer));
        Vector2f location = new Vector2f(10f, 20f);
        Vector2f velocity = new Vector2f(1f, 0f);
        CombatGlow.Burst burst = new CombatGlow.Burst(Color.RED, 2f, 0.5f, 1.5f, 3f, 0.1f, 0.8f, true);

        burst.play(location, null, velocity, 100f);
        burst.play(location, null, velocity, 100f, Color.BLUE);

        verify(renderer).flash(location, null, Color.RED, 200f, 0.5f, 1.5f);
        verify(renderer).flash(location, null, Color.BLUE, 200f, 0.5f, 1.5f);
        verify(renderer, times(2)).ripple(location, velocity, 300f, 10f, 0.8f, true);
    }
}
