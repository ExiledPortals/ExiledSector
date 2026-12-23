package exiledsector.harness;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

final class RecordFighterSystemStep implements HarnessStep {

    static final float TIMEOUT_MARGIN_SECONDS = 30f;

    private final String wingPrefix;
    private final String dataName;
    private final float combatSeconds;
    private final Set<ShipAPI> fightersWithSystemOn = Collections.newSetFromMap(new IdentityHashMap<>());
    private float startedAt = Float.NaN;
    private String systemId;
    private String systemName;
    private int activations;
    private float peakEffectLevel;
    private float peakSpeed;
    private float peakTopSpeed;
    private float topSpeedWithoutSystem;

    RecordFighterSystemStep(String wingPrefix, String dataName, float combatSeconds) {
        this.wingPrefix = wingPrefix;
        this.dataName = dataName;
        this.combatSeconds = combatSeconds;
    }

    @Override
    public String name() {
        return "recordFighterSystem of wings " + wingPrefix + "* as " + dataName + " for " + combatSeconds + " combat s";
    }

    @Override
    public float timeoutSeconds() {
        return combatSeconds + TIMEOUT_MARGIN_SECONDS;
    }

    @Override
    public StepOutcome advance(StepContext context) throws JSONException {
        CombatEngineAPI engine = SimulatorAccess.combat();
        if (engine == null) {
            return StepOutcome.failed("recordFighterSystem only works in combat; run a simulate step first");
        }
        float now = engine.getTotalElapsedTime(false);
        if (Float.isNaN(startedAt)) {
            startedAt = now;
        }
        for (ShipAPI fighter : engine.getShips()) {
            if (fighter.isFighter() && fighter.isAlive() && fighter.getWing() != null && fighter.getWing().getSpec().getId().startsWith(wingPrefix)) {
                watch(fighter);
            }
        }
        if (now - startedAt < combatSeconds) {
            return StepOutcome.running(activations + " activations so far");
        }
        if (activations == 0) {
            return StepOutcome.failed(systemId == null ? "no fighter of a wing starting with " + wingPrefix + " had a ship system"
                    : "no fighter turned on " + systemId + " in " + combatSeconds + " combat seconds");
        }
        context.results().addData(dataName, new JSONObject()
                .put("systemId", systemId)
                .put("systemName", systemName)
                .put("activations", activations)
                .put("peakEffectLevel", peakEffectLevel)
                .put("peakSpeed", peakSpeed)
                .put("peakTopSpeed", peakTopSpeed)
                .put("topSpeedWithoutSystem", topSpeedWithoutSystem));
        return StepOutcome.passed("fighters turned on " + systemName + " " + activations + " times, reaching " + Math.round(peakSpeed)
                + " su/s against a top speed of " + Math.round(peakTopSpeed) + " (" + Math.round(topSpeedWithoutSystem) + " without it)");
    }

    private void watch(ShipAPI fighter) {
        ShipSystemAPI system = fighter.getSystem();
        if (system == null) {
            return;
        }
        systemId = system.getId();
        systemName = system.getDisplayName();
        if (!system.isActive()) {
            topSpeedWithoutSystem = fighter.getMaxSpeed();
            fightersWithSystemOn.remove(fighter);
            return;
        }
        if (fightersWithSystemOn.add(fighter)) {
            activations++;
        }
        peakEffectLevel = Math.max(peakEffectLevel, system.getEffectLevel());
        peakSpeed = Math.max(peakSpeed, fighter.getVelocity().length());
        peakTopSpeed = Math.max(peakTopSpeed, fighter.getMaxSpeed());
    }
}
