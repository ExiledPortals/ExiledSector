package exiledsector.harness;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.GuidedMissileAI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class RecordMissilesStep implements HarnessStep {

    static final String DEFAULT_WEAPON_PREFIX = "exiledSector_weapon_";

    private final String weaponPrefix;
    private final String dataName;

    RecordMissilesStep(String weaponPrefix, String dataName) {
        this.weaponPrefix = weaponPrefix;
        this.dataName = dataName;
    }

    @Override
    public String name() {
        return "recordMissiles of weapons " + weaponPrefix + "* as " + dataName;
    }

    @Override
    public StepOutcome advance(StepContext context) throws JSONException {
        CombatEngineAPI engine = SimulatorAccess.combat();
        if (engine == null) {
            return StepOutcome.failed("recordMissiles only works in combat; run a simulate step first");
        }
        List<MissileAPI> missiles = matchingMissiles(engine);
        if (missiles.isEmpty()) {
            return StepOutcome.running("no missile of a weapon starting with " + weaponPrefix + " is out yet");
        }
        JSONArray records = new JSONArray();
        for (MissileAPI missile : missiles) {
            records.put(describe(missile));
        }
        context.results().addData(dataName, new JSONObject().put("missiles", records));
        MissileAPI firstMissile = missiles.get(0);
        return StepOutcome.passed(missiles.size() + " missiles out; the first is " + (firstMissile.isGuided() ? "guided" : "unguided")
                + " with a turn rate of " + firstMissile.getMaxTurnRate() + ", turn acceleration of " + firstMissile.getTurnAcceleration()
                + " and top speed of " + firstMissile.getMaxSpeed());
    }

    private List<MissileAPI> matchingMissiles(CombatEngineAPI engine) {
        List<MissileAPI> missiles = new ArrayList<>();
        for (MissileAPI missile : engine.getMissiles()) {
            if (missile.getWeaponSpec() != null && missile.getWeaponSpec().getWeaponId().startsWith(weaponPrefix) && !missile.isFizzling()) {
                missiles.add(missile);
            }
        }
        return missiles;
    }

    private static JSONObject describe(MissileAPI missile) throws JSONException {
        CombatEntityAPI target = missile.getMissileAI() instanceof GuidedMissileAI guided ? guided.getTarget() : null;
        return new JSONObject()
                .put("weaponId", missile.getWeaponSpec().getWeaponId())
                .put("weaponName", missile.getWeaponSpec().getWeaponName())
                .put("guided", missile.isGuided())
                .put("maxTurnRate", missile.getMaxTurnRate())
                .put("turnAcceleration", missile.getTurnAcceleration())
                .put("maxSpeed", missile.getMaxSpeed())
                .put("target", target instanceof ShipAPI targetShip ? String.valueOf(targetShip.getName()) : String.valueOf(target));
    }
}
