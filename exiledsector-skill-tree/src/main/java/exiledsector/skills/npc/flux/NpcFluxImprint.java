package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import exiledsector.skills.npc.record.NpcMemberMemory;

record NpcFluxImprint(float dissipationMult, NpcFluxCosts costMults) {

    static final String MEMORY_KEY = "$exiledSector_npcFluxImprintsByMember";
    static final String SHIP_KEYED_MEMORY_KEY = "$exiledSector_npcFluxImprints";
    static final NpcFluxImprint NEUTRAL = new NpcFluxImprint(1f, NpcFluxCosts.UNCHANGED);
    private static final String SEPARATOR = ";";
    private static final int FIELD_COUNT = 5;

    static NpcFluxImprint between(NpcFluxBaseline before, MutableShipStatsAPI after) {
        float dissipationMult = NpcFluxCosts.ratio(after.getFluxDissipation().getModifiedValue(), before.dissipation().getModifiedValue());
        return new NpcFluxImprint(dissipationMult, NpcFluxCosts.of(after).relativeTo(before.costs()));
    }

    static NpcFluxImprint stored(MemoryAPI fleetMemory, String memberId) {
        String encoded = NpcMemberMemory.peek(fleetMemory, MEMORY_KEY, memberId);
        return encoded == null ? null : decode(encoded);
    }

    void store(MemoryAPI fleetMemory, String memberId) {
        NpcMemberMemory.of(fleetMemory, MEMORY_KEY).put(memberId, encode());
        fleetMemory.unset(SHIP_KEYED_MEMORY_KEY);
    }

    static void forget(MemoryAPI fleetMemory, String memberId) {
        NpcMemberMemory.forget(fleetMemory, MEMORY_KEY, memberId);
    }

    String encode() {
        return String.join(SEPARATOR, Float.toString(dissipationMult), Float.toString(costMults.ballistic()), Float.toString(costMults.energy()),
                Float.toString(costMults.missile()), Float.toString(costMults.beam()));
    }

    static NpcFluxImprint decode(String encoded) {
        String[] fields = encoded.split(SEPARATOR);
        if (fields.length < FIELD_COUNT) {
            return null;
        }
        try {
            return new NpcFluxImprint(Float.parseFloat(fields[0]), new NpcFluxCosts(Float.parseFloat(fields[1]), Float.parseFloat(fields[2]),
                    Float.parseFloat(fields[3]), Float.parseFloat(fields[4])));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
