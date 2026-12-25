package exiledsector.harness;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.persistence.ShipRecords;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.ui.refit.UiReflection;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class RecordTooltipPreviewStep implements HarnessStep {

    static final String SANDBOX_CLASS = "weapontooltippreview.sim.EngineSandbox";
    static final String SHARED_SANDBOX_FIELD = "shared";
    static final String ENGINE_FIELD = "engine";
    private static final int PREVIEW_OWNER = 0;

    private final String dataName;
    private final int minNodes;

    RecordTooltipPreviewStep(String dataName, int minNodes) {
        this.dataName = dataName;
        this.minNodes = minNodes;
    }

    @Override
    public String name() {
        return "recordTooltipPreview as " + dataName + (minNodes > 0 ? ", at least " + minNodes + " nodes" : "");
    }

    @Override
    public StepOutcome advance(StepContext context) throws Throwable {
        CombatEngineAPI previewEngine = previewEngine();
        if (previewEngine == null) {
            return StepOutcome.running("Weapon Tooltip Preview has no preview battle yet; hover a weapon or wing in the refit screen first");
        }
        JSONArray ships = new JSONArray();
        List<String> previewShips = new ArrayList<>();
        int fewestNodes = Integer.MAX_VALUE;
        for (ShipAPI ship : previewEngine.getShips()) {
            if (ship.getOwner() != PREVIEW_OWNER || ship.isFighter()) {
                continue;
            }
            JSONObject shipJson = describe(ship);
            ships.put(shipJson);
            int nodes = shipJson.getInt("allocatedNodes");
            fewestNodes = Math.min(fewestNodes, nodes);
            previewShips.add(ship.getHullSpec().getHullId() + " with " + nodes + " nodes, ballistic rate of fire x"
                    + shipJson.getDouble("ballisticRoFMult"));
        }
        if (previewShips.isEmpty()) {
            return StepOutcome.running("the preview battle has no firing ship yet");
        }
        context.results().addData(dataName, new JSONObject().put("ships", ships));
        String detail = String.join("; ", previewShips);
        return fewestNodes < minNodes ? StepOutcome.failed("a preview ship runs fewer than " + minNodes + " nodes: " + detail)
                : StepOutcome.passed(detail);
    }

    private static JSONObject describe(ShipAPI ship) throws Throwable {
        FleetMemberAPI member = ship.getFleetMember();
        ShipSkillData shipData = ShipRecords.resolve(member, ship.getVariant());
        MutableShipStatsAPI stats = ship.getMutableStats();
        return new JSONObject()
                .put("hullId", ship.getHullSpec().getHullId())
                .put("memberId", member == null ? JSONObject.NULL : member.getId())
                .put("allocatedNodes", shipData == null ? 0 : shipData.getAllocatedNodeIds().size())
                .put("ballisticRoFMult", stats.getBallisticRoFMult().getModifiedValue())
                .put("energyRoFMult", stats.getEnergyRoFMult().getModifiedValue())
                .put("ballisticDamageMult", stats.getBallisticWeaponDamageMult().getModifiedValue())
                .put("stats", ShipStatsDump.of(ship));
    }

    private static CombatEngineAPI previewEngine() throws Throwable {
        Class<?> sandboxClass;
        try {
            sandboxClass = Class.forName(SANDBOX_CLASS, false, Global.getSettings().getScriptClassLoader());
        } catch (ClassNotFoundException e) {
            return null;
        }
        for (UiReflection.DeclaredField field : UiReflection.staticFields(sandboxClass)) {
            if (SHARED_SANDBOX_FIELD.equals(field.name())) {
                Object sandbox = UiReflection.getter(field).invoke();
                return UiReflection.fieldNamed(sandbox, ENGINE_FIELD, CombatEngineAPI.class);
            }
        }
        return null;
    }
}
