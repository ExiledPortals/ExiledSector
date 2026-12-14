package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;

import java.util.HashMap;
import java.util.Map;

record NpcFluxImprint(float dissipationMult, NpcFluxCosts costMults, int reservedOp) {

    static final String MEMORY_KEY = "$exiledSector_npcFluxImprints";
    static final NpcFluxImprint NEUTRAL = new NpcFluxImprint(1f, NpcFluxCosts.UNCHANGED, 0);
    private static final String SEPARATOR = ";";
    private static final int FIELD_COUNT = 6;

    static NpcFluxImprint between(NpcFluxBaseline before, MutableShipStatsAPI after, int reservedOp) {
        float dissipationMult = NpcFluxCosts.ratio(after.getFluxDissipation().getModifiedValue(), before.dissipation().getModifiedValue());
        return new NpcFluxImprint(dissipationMult, NpcFluxCosts.of(after).relativeTo(before.costs()), reservedOp);
    }

    static NpcFluxImprint stored(MemoryAPI fleetMemory, String shipKey) {
        Object stored = fleetMemory == null ? null : fleetMemory.get(MEMORY_KEY);
        return stored instanceof Map<?, ?> imprintsByShip && imprintsByShip.get(shipKey) instanceof String encoded ? decode(encoded) : null;
    }

    void store(MemoryAPI fleetMemory, String shipKey) {
        imprintsByShip(fleetMemory).put(shipKey, encode());
    }

    static void forget(MemoryAPI fleetMemory, String shipKey) {
        Object stored = fleetMemory == null ? null : fleetMemory.get(MEMORY_KEY);
        if (stored instanceof Map<?, ?> imprintsByShip) {
            imprintsByShip.remove(shipKey);
        }
    }

    String encode() {
        return String.join(SEPARATOR, Float.toString(dissipationMult), Float.toString(costMults.ballistic()), Float.toString(costMults.energy()),
                Float.toString(costMults.missile()), Float.toString(costMults.beam()), Integer.toString(reservedOp));
    }

    static NpcFluxImprint decode(String encoded) {
        String[] fields = encoded.split(SEPARATOR);
        if (fields.length != FIELD_COUNT) {
            return null;
        }
        try {
            return new NpcFluxImprint(Float.parseFloat(fields[0]), new NpcFluxCosts(Float.parseFloat(fields[1]), Float.parseFloat(fields[2]),
                    Float.parseFloat(fields[3]), Float.parseFloat(fields[4])), Integer.parseInt(fields[5]));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // fleet memory is a raw Object store; this key is only ever written as a HashMap<String, String>
    @SuppressWarnings("unchecked")
    private static Map<String, String> imprintsByShip(MemoryAPI fleetMemory) {
        Object stored = fleetMemory.get(MEMORY_KEY);
        if (stored instanceof Map<?, ?>) {
            return (Map<String, String>) stored;
        }
        Map<String, String> imprintsByShip = new HashMap<>();
        fleetMemory.set(MEMORY_KEY, imprintsByShip);
        return imprintsByShip;
    }
}
