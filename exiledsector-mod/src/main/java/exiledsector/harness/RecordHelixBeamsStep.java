package exiledsector.harness;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.loading.BeamWeaponSpecAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import exiledsector.skills.skilleffect.weapon.HelixBeams;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class RecordHelixBeamsStep implements HarnessStep {

    static final float DEFAULT_COMBAT_SECONDS = 20f;
    static final float DEFAULT_MIN_SWEEP_DEGREES = 0.5f;
    static final int NO_DRONE_CHECK = -1;
    static final String SPLIT_BEAM_DRONE_HULL_ID = "exiledSector_split_beam_drone";

    record Expectations(float minSweepDegrees, int minArmorCells, int splitDrones, int splitDroneBeams) {
    }

    private static final class WeaponRecord {
        private final String weaponId;
        private final List<Float> sweptAngles;
        private float[] lowestAngles = new float[0];
        private float[] highestAngles = new float[0];
        private int mostBeams;
        private boolean helix;

        private WeaponRecord(WeaponAPI weapon) {
            weaponId = HelixStrandTally.label(weapon);
            sweptAngles = weapon.getSpec() instanceof BeamWeaponSpecAPI spec ? sweptAngles(weapon.getSlot(), spec) : null;
        }

        private void sample(WeaponAPI weapon) {
            List<BeamAPI> beams = weapon.getBeams();
            if (beams == null || beams.isEmpty()) {
                return;
            }
            mostBeams = Math.max(mostBeams, beams.size());
            for (BeamAPI beam : beams) {
                helix |= HelixBeams.strandOf(beam).index() > 0;
            }
            if (sweptAngles == null) {
                return;
            }
            if (lowestAngles.length != sweptAngles.size()) {
                lowestAngles = new float[sweptAngles.size()];
                highestAngles = new float[sweptAngles.size()];
                for (int index = 0; index < sweptAngles.size(); index++) {
                    lowestAngles[index] = sweptAngles.get(index);
                    highestAngles[index] = sweptAngles.get(index);
                }
            }
            for (int index = 0; index < sweptAngles.size(); index++) {
                float angle = sweptAngles.get(index);
                lowestAngles[index] = Math.min(lowestAngles[index], angle);
                highestAngles[index] = Math.max(highestAngles[index], angle);
            }
        }

        private float widestSweep() {
            float widest = 0f;
            for (int index = 0; index < lowestAngles.length; index++) {
                widest = Math.max(widest, highestAngles[index] - lowestAngles[index]);
            }
            return widest;
        }

        private JSONObject toJson(HelixStrandTally strands) throws JSONException {
            JSONArray sweeps = new JSONArray();
            for (int index = 0; index < lowestAngles.length; index++) {
                sweeps.put(Math.round((highestAngles[index] - lowestAngles[index]) * 100f) / 100f);
            }
            return new JSONObject().put("weapon", weaponId).put("helix", helix).put("mostBeams", mostBeams).put("sweepDegreesPerBeam", sweeps)
                    .put("strands", strands.toJson(weaponId));
        }

        private static List<Float> sweptAngles(WeaponSlotAPI slot, BeamWeaponSpecAPI spec) {
            if (slot == null) {
                return null;
            }
            if (slot.isHardpoint()) {
                return spec.getHardpointAngleOffsets();
            }
            return slot.isTurret() ? spec.getTurretAngleOffsets() : spec.getHiddenAngleOffsets();
        }
    }

    private final String shipSelector;
    private final String dataName;
    private final float combatSeconds;
    private final Expectations expectations;
    private final Map<WeaponAPI, WeaponRecord> weaponRecords = new IdentityHashMap<>();
    private ShipAPI ship;
    private HelixStrandTally strandTally;
    private float startElapsed;
    private int mostSplitDrones;
    private int mostBeamsPerSplitDrone;

    RecordHelixBeamsStep(String shipSelector, String dataName, float combatSeconds, Expectations expectations) {
        if (!(combatSeconds > 0f)) {
            throw new IllegalArgumentException("recordHelixBeams records for more than 0 seconds, not " + combatSeconds);
        }
        this.shipSelector = shipSelector;
        this.dataName = dataName;
        this.combatSeconds = combatSeconds;
        this.expectations = expectations;
    }

    @Override
    public String name() {
        return "recordHelixBeams " + dataName + " on " + shipSelector + " for " + combatSeconds + " combat s";
    }

    @Override
    public StepOutcome advance(StepContext context) throws Throwable {
        CombatEngineAPI engine = SimulatorAccess.combat();
        if (engine == null) {
            stopListening();
            return StepOutcome.failed("recordHelixBeams only works in combat; run a simulate step first");
        }
        if (ship == null) {
            ship = CombatShips.find(engine, shipSelector);
            if (ship == null) {
                return StepOutcome.running("no ship matches \"" + shipSelector + "\" yet");
            }
            strandTally = new HelixStrandTally(ship);
            ship.addListener(strandTally);
            startElapsed = engine.getTotalElapsedTime(false);
        }
        if (!engine.isPaused()) {
            sample(engine);
        }
        float elapsed = engine.getTotalElapsedTime(false) - startElapsed;
        if (elapsed < combatSeconds && engine.isEntityInPlay(ship)) {
            return StepOutcome.RUNNING;
        }
        stopListening();
        context.results().addData(dataName, toJson(elapsed));
        return verdict(elapsed);
    }

    private void sample(CombatEngineAPI engine) {
        for (WeaponAPI weapon : ship.getAllWeapons()) {
            if (weapon.isBeam()) {
                weaponRecords.computeIfAbsent(weapon, WeaponRecord::new).sample(weapon);
            }
        }
        int splitDrones = 0;
        for (ShipAPI other : engine.getShips()) {
            if (other.getHullSpec() == null || !SPLIT_BEAM_DRONE_HULL_ID.equals(other.getHullSpec().getHullId()) || !engine.isEntityInPlay(other)) {
                continue;
            }
            splitDrones++;
            if (!other.hasListener(strandTally)) {
                other.addListener(strandTally);
            }
            for (WeaponAPI droneWeapon : other.getAllWeapons()) {
                List<BeamAPI> droneBeams = droneWeapon.getBeams();
                mostBeamsPerSplitDrone = Math.max(mostBeamsPerSplitDrone, droneBeams == null ? 0 : droneBeams.size());
            }
        }
        mostSplitDrones = Math.max(mostSplitDrones, splitDrones);
    }

    private StepOutcome verdict(float elapsed) {
        List<String> problems = new ArrayList<>();
        List<WeaponRecord> helixWeapons = weaponRecords.values().stream().filter(record -> record.helix).toList();
        if (helixWeapons.isEmpty()) {
            problems.add("no beam weapon fired a second helix beam");
        }
        float widestSweep = 0f;
        for (WeaponRecord record : helixWeapons) {
            widestSweep = Math.max(widestSweep, record.widestSweep());
            int mostArmorCells = 0;
            for (int strand = 0; strand < HelixStrandTally.STRANDS; strand++) {
                if (strandTally.damage(record.weaponId, strand) <= 0f) {
                    problems.add(record.weaponId + " strand " + strand + " dealt no damage");
                }
                mostArmorCells = Math.max(mostArmorCells, strandTally.armorCells(record.weaponId, strand));
            }
            if (mostArmorCells < expectations.minArmorCells()) {
                problems.add(String.format(Locale.ROOT, "%s strands hit at most %d armor cells, fewer than %d", record.weaponId,
                        mostArmorCells, expectations.minArmorCells()));
            }
        }
        if (!helixWeapons.isEmpty() && widestSweep < expectations.minSweepDegrees()) {
            problems.add(String.format(Locale.ROOT, "the widest sweep was %.2f degrees, below %.2f", widestSweep, expectations.minSweepDegrees()));
        }
        if (expectations.splitDrones() != NO_DRONE_CHECK) {
            if (mostSplitDrones != expectations.splitDrones()) {
                problems.add("at most " + mostSplitDrones + " Lion's Gaze drones were out at once, not " + expectations.splitDrones());
            }
            if (expectations.splitDrones() > 0 && strandTally.splitDroneDamage() <= 0f) {
                problems.add("Lion's Gaze drones dealt no damage");
            }
        }
        if (expectations.splitDroneBeams() != NO_DRONE_CHECK && mostBeamsPerSplitDrone != expectations.splitDroneBeams()) {
            problems.add("Lion's Gaze drones fired at most " + mostBeamsPerSplitDrone + " beams at once, not " + expectations.splitDroneBeams());
        }
        String detail = String.format(Locale.ROOT, "%d helix weapons on %s over %.1f combat s, widest sweep %.2f degrees, %d Lion's Gaze drones at most%s",
                helixWeapons.size(), CombatShips.describe(ship), elapsed, widestSweep, mostSplitDrones, engineDropped() ? ", the ship left the battle" : "");
        return problems.isEmpty() ? StepOutcome.passed(detail) : StepOutcome.failed(detail + "; " + String.join("; ", problems));
    }

    private boolean engineDropped() {
        CombatEngineAPI engine = SimulatorAccess.combat();
        return engine != null && ship != null && !engine.isEntityInPlay(ship);
    }

    private JSONObject toJson(float elapsed) throws JSONException {
        JSONArray weapons = new JSONArray();
        for (WeaponRecord record : weaponRecords.values()) {
            weapons.put(record.toJson(strandTally));
        }
        return new JSONObject().put("ship", CombatShips.describe(ship)).put("combatSeconds", elapsed).put("weapons", weapons)
                .put("mostSplitDrones", mostSplitDrones).put("mostBeamsPerSplitDrone", mostBeamsPerSplitDrone)
                .put("splitDroneDamage", strandTally.splitDroneDamage());
    }

    private void stopListening() {
        if (ship != null && strandTally != null) {
            ship.removeListener(strandTally);
        }
    }

    @Override
    public float timeoutSeconds() {
        return Math.max(DEFAULT_TIMEOUT_SECONDS, combatSeconds * 2f + DEFAULT_TIMEOUT_SECONDS);
    }
}
