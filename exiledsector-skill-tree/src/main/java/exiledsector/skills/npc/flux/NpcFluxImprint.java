package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;

import java.util.HashMap;
import java.util.Map;

record NpcFluxImprint(float dissipationMult, NpcFluxCosts costMults, int reservedOp) {

    static final String MEMORY_KEY = "$exiledSector_npcFluxImprintsByMember";
    static final String SHIP_KEYED_MEMORY_KEY = "$exiledSector_npcFluxImprints";
    static final NpcFluxImprint NEUTRAL = new NpcFluxImprint(1f, NpcFluxCosts.UNCHANGED, 0);
    private static final String SEPARATOR = ";";
    private static final int FIELD_COUNT = 6;

    static NpcFluxImprint between(NpcFluxBaseline before, MutableShipStatsAPI after, int reservedOp) {
        float dissipationMult = NpcFluxCosts.ratio(after.getFluxDissipation().getModifiedValue(), before.dissipation().getModifiedValue());
        return new NpcFluxImprint(dissipationMult, NpcFluxCosts.of(after).relativeTo(before.costs()), reservedOp);
    }

    static NpcFluxImprint stored(MemoryAPI fleetMemory, String memberId) {
        Object stored = fleetMemory == null ? null : fleetMemory.get(MEMORY_KEY);
        return stored instanceof Map<?, ?> imprintsByMemberId && imprintsByMemberId.get(memberId) instanceof String encoded ? decode(encoded) : null;
    }

    void store(MemoryAPI fleetMemory, String memberId) {
        imprintsByMemberId(fleetMemory).put(memberId, encode());
        fleetMemory.unset(SHIP_KEYED_MEMORY_KEY);
    }

    static void forget(MemoryAPI fleetMemory, String memberId) {
        Object stored = fleetMemory == null ? null : fleetMemory.get(MEMORY_KEY);
        if (stored instanceof Map<?, ?> imprintsByMemberId) {
            imprintsByMemberId.remove(memberId);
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
    private static Map<String, String> imprintsByMemberId(MemoryAPI fleetMemory) {
        Object stored = fleetMemory.get(MEMORY_KEY);
        if (stored instanceof Map<?, ?>) {
            return (Map<String, String>) stored;
        }
        Map<String, String> imprintsByMemberId = new HashMap<>();
        fleetMemory.set(MEMORY_KEY, imprintsByMemberId);
        return imprintsByMemberId;
    }
}
