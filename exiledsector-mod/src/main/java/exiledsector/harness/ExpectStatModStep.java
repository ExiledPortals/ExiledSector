package exiledsector.harness;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

final class ExpectStatModStep implements HarnessStep {

    private static final String[] MOD_KINDS = {"flat", "percent", "mult"};

    private final String shipSelector;
    private final String sourcePrefix;
    private final String statName;
    private final boolean present;

    ExpectStatModStep(String shipSelector, String sourcePrefix, String statName, boolean present) {
        if (sourcePrefix == null || sourcePrefix.isBlank()) {
            throw new IllegalArgumentException("expectStatMod needs the start of a modifier source id, such as \"exiledSector_officerSkill_\"");
        }
        this.shipSelector = shipSelector;
        this.sourcePrefix = sourcePrefix;
        this.statName = statName == null || statName.isBlank() ? null : statName;
        this.present = present;
    }

    @Override
    public String name() {
        return "expectStatMod " + (present ? "" : "no ") + sourcePrefix + "* on " + shipSelector + (statName == null ? "" : " " + statName);
    }

    @Override
    public StepOutcome advance(StepContext context) throws Throwable {
        CombatEngineAPI engine = SimulatorAccess.combat();
        if (engine == null) {
            return StepOutcome.failed("expectStatMod only works in combat; run a simulate step first");
        }
        ShipAPI ship = CombatShips.find(engine, shipSelector);
        if (ship == null) {
            return StepOutcome.running("no ship in the combat matches \"" + shipSelector + "\"; use player, enemy, a hull id, a variant id or a ship name");
        }
        List<String> matches = matchingMods(ShipStatsDump.of(ship).getJSONObject("modifiedStats"));
        String shipName = CombatShips.describe(ship);
        if (present && matches.isEmpty()) {
            return StepOutcome.failed(shipName + " has no modifier from " + sourcePrefix + "*" + (statName == null ? "" : " on " + statName));
        }
        if (!present && !matches.isEmpty()) {
            return StepOutcome.failed(shipName + " has modifiers from " + sourcePrefix + "*: " + String.join(", ", matches));
        }
        return StepOutcome.passed(present ? shipName + " has " + String.join(", ", matches) : shipName + " has no modifier from " + sourcePrefix + "*");
    }

    private List<String> matchingMods(JSONObject modifiedStats) throws JSONException {
        List<String> matches = new ArrayList<>();
        Iterator<?> statNames = modifiedStats.keys();
        while (statNames.hasNext()) {
            String stat = String.valueOf(statNames.next());
            if (statName != null && !statName.equals(stat)) {
                continue;
            }
            JSONObject statJson = modifiedStats.getJSONObject(stat);
            for (String kind : MOD_KINDS) {
                JSONObject mods = statJson.optJSONObject(kind);
                Iterator<?> sources = mods == null ? null : mods.keys();
                while (sources != null && sources.hasNext()) {
                    String source = String.valueOf(sources.next());
                    if (source.startsWith(sourcePrefix)) {
                        Object mod = mods.get(source);
                        Object value = mod instanceof JSONObject described ? described.get("value") : mod;
                        matches.add(stat + " " + kind + " " + value + " (" + source + ")");
                    }
                }
            }
        }
        return matches;
    }
}
