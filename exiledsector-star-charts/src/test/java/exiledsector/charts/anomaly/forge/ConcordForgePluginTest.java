package exiledsector.charts.anomaly.forge;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ConcordForgePluginTest {

    @Test
    void theGlowShinesUntilSilencedThenFadesOutOverTheSilence() {
        ConcordForgePlugin glow = new ConcordForgePlugin();
        glow.advance(1f);
        assertEquals(1f, glow.brightness());

        glow.silence();
        glow.advance(ConcordForgePlugin.SILENCE_SECONDS / 2f);
        assertEquals(0.5f, glow.brightness(), 0.001f);

        glow.advance(ConcordForgePlugin.SILENCE_SECONDS);
        assertEquals(0f, glow.brightness());
    }

    @Test
    void aForgeLoadedAfterItWasSilencedStaysDark() {
        ConcordForgePlugin glow = new ConcordForgePlugin();
        glow.silence();

        assertEquals(0f, glow.brightness());
    }
}
