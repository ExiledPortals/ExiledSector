package exiledsector.harness;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class RecordFightersStep implements HarnessStep {

    static final String DEFAULT_WING_PREFIX = "exiledSector_wing_";

    private final String wingPrefix;
    private final String dataName;
    private final boolean targetFirst;

    RecordFightersStep(String wingPrefix, String dataName, boolean targetFirst) {
        this.wingPrefix = wingPrefix;
        this.dataName = dataName;
        this.targetFirst = targetFirst;
    }

    @Override
    public String name() {
        return "recordFighters of wings " + wingPrefix + "* as " + dataName;
    }

    @Override
    public StepOutcome advance(StepContext context) throws JSONException {
        CombatEngineAPI engine = SimulatorAccess.combat();
        if (engine == null) {
            return StepOutcome.failed("recordFighters only works in combat; run a simulate step first");
        }
        List<ShipAPI> fighters = matchingFighters(engine);
        if (fighters.isEmpty()) {
            return StepOutcome.running("no fighter of a wing starting with " + wingPrefix + " is out yet");
        }
        JSONArray records = new JSONArray();
        for (ShipAPI fighter : fighters) {
            records.put(describe(fighter));
        }
        context.results().addData(dataName, new JSONObject().put("fighters", records));
        ShipAPI firstFighter = fighters.get(0);
        if (targetFirst && engine.getPlayerShip() != null) {
            engine.getPlayerShip().setShipTarget(firstFighter);
        }
        return StepOutcome.passed(fighters.size() + " fighters out; the first flies as " + firstFighter.getHullSpec().getHullName()
                + " in wing " + firstFighter.getWing().getSpec().getWingName());
    }

    private List<ShipAPI> matchingFighters(CombatEngineAPI engine) {
        List<ShipAPI> fighters = new ArrayList<>();
        for (ShipAPI ship : engine.getShips()) {
            if (ship.isFighter() && ship.isAlive() && ship.getWing() != null && ship.getWing().getSpec().getId().startsWith(wingPrefix)) {
                fighters.add(ship);
            }
        }
        return fighters;
    }

    private static JSONObject describe(ShipAPI fighter) throws JSONException {
        ShipHullSpecAPI hullSpec = fighter.getHullSpec();
        ShipHullSpecAPI baseHull = hullSpec.getBaseHull();
        return new JSONObject()
                .put("shipName", String.valueOf(fighter.getName()))
                .put("wingId", fighter.getWing().getSpec().getId())
                .put("wingName", fighter.getWing().getSpec().getWingName())
                .put("variantId", fighter.getVariant().getHullVariantId())
                .put("hullId", hullSpec.getHullId())
                .put("baseHullId", hullSpec.getBaseHullId())
                .put("hullName", hullSpec.getHullName())
                .put("hullNameWithDashClass", hullSpec.getHullNameWithDashClass())
                .put("baseHullName", baseHull == null ? "none" : baseHull.getHullName())
                .put("designation", hullSpec.getDesignation())
                .put("owner", fighter.getOwner());
    }
}
