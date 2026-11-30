package exiledsector.harness;

import com.fs.starfarer.api.combat.BaseCombatLayeredRenderingPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEngineLayers;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.ViewportAPI;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;

final class RecordModulesStep implements HarnessStep {

    static final float DEFAULT_COMBAT_SECONDS = 20f;
    static final float NO_LIMIT = Float.MAX_VALUE;

    private final String dataName;
    private final float combatSeconds;
    private final float maxShake;
    private ModuleShakeTally tally;
    private RenderSampler renderSampler;
    private CombatEntityAPI renderEntity;
    private float startElapsed;

    RecordModulesStep(String dataName, float combatSeconds, float maxShake) {
        this.dataName = dataName;
        this.combatSeconds = combatSeconds;
        this.maxShake = maxShake;
    }

    @Override
    public String name() {
        return "recordModules " + dataName + " for " + combatSeconds + " combat s";
    }

    @Override
    public StepOutcome advance(StepContext context) throws Throwable {
        CombatEngineAPI engine = SimulatorAccess.combat();
        if (engine == null) {
            stopRendering(null);
            return StepOutcome.failed("recordModules only works in combat; run a simulate step first");
        }
        if (tally == null) {
            tally = new ModuleShakeTally();
            renderSampler = new RenderSampler(engine, tally);
            renderEntity = engine.addLayeredRenderingPlugin(renderSampler);
            startElapsed = engine.getTotalElapsedTime(false);
        }
        if (!engine.isPaused()) {
            tally.sample(engine, ModuleShakeTally.Phase.ADVANCE);
        }
        float elapsed = engine.getTotalElapsedTime(false) - startElapsed;
        if (elapsed < combatSeconds) {
            return StepOutcome.RUNNING;
        }
        stopRendering(engine);
        context.results().addData(dataName, tally.toJson(elapsed));
        List<ModuleShakeTally.ModuleTrack> tracks = tally.byShake();
        if (tracks.isEmpty()) {
            return StepOutcome.failed("no ship with attached modules was in the fight");
        }
        ModuleShakeTally.ModuleTrack worst = tracks.get(0);
        String detail = String.format(Locale.ROOT, "%d modules over %.1f combat s; most shaken %s at %.3f a frame on average",
                tracks.size(), elapsed, worst.describe(), worst.shake());
        return worst.shake() > maxShake ? StepOutcome.failed(detail + ", above the allowed " + maxShake) : StepOutcome.passed(detail);
    }

    private void stopRendering(CombatEngineAPI engine) {
        if (renderSampler != null) {
            renderSampler.expired = true;
        }
        if (engine != null && renderEntity != null) {
            engine.removeEntity(renderEntity);
        }
        renderEntity = null;
    }

    @Override
    public float timeoutSeconds() {
        return Math.max(DEFAULT_TIMEOUT_SECONDS, combatSeconds * 2f + DEFAULT_TIMEOUT_SECONDS);
    }

    static final class RenderSampler extends BaseCombatLayeredRenderingPlugin {

        private static final float RENDER_RADIUS = 1000000f;

        private final CombatEngineAPI engine;
        private final ModuleShakeTally tally;
        private boolean expired;

        RenderSampler(CombatEngineAPI engine, ModuleShakeTally tally) {
            this.engine = engine;
            this.tally = tally;
        }

        @Override
        public EnumSet<CombatEngineLayers> getActiveLayers() {
            return EnumSet.of(CombatEngineLayers.ABOVE_SHIPS_LAYER);
        }

        @Override
        public float getRenderRadius() {
            return RENDER_RADIUS;
        }

        @Override
        public boolean isExpired() {
            return expired;
        }

        @Override
        public void render(CombatEngineLayers layer, ViewportAPI viewport) {
            if (!expired && !engine.isPaused()) {
                tally.sample(engine, ModuleShakeTally.Phase.RENDER);
            }
        }
    }
}
