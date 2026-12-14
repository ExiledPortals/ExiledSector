package exiledsector.skills.npc.audit;

import exiledsector.data.EnumKeys;

import java.util.Map;
import java.util.StringJoiner;
import java.util.TreeMap;

public record NpcAuditRepair(String memberId, Kind kind, String value, Map<String, String> weaponIdsBySlot) {

    static final String SEPARATOR = ":";
    static final String SWAPS_SEPARATOR = "|";
    static final String SWAP_SEPARATOR = ",";
    static final String SLOT_SEPARATOR = "=";

    public enum Kind {
        JOB,
        ROLE,
        WEAPONS;

        String key() {
            return EnumKeys.key(this);
        }
    }

    public NpcAuditRepair {
        weaponIdsBySlot = weaponIdsBySlot == null || weaponIdsBySlot.isEmpty() ? Map.of() : Map.copyOf(weaponIdsBySlot);
    }

    static NpcAuditRepair job(String memberId, String jobId) {
        return new NpcAuditRepair(memberId, Kind.JOB, jobId, Map.of());
    }

    static NpcAuditRepair role(String memberId, String fitRoleId) {
        return new NpcAuditRepair(memberId, Kind.ROLE, fitRoleId, Map.of());
    }

    static NpcAuditRepair weapons(String memberId, String checkId) {
        return new NpcAuditRepair(memberId, Kind.WEAPONS, checkId, Map.of());
    }

    NpcAuditRepair withSwaps(Map<String, String> swaps) {
        return new NpcAuditRepair(memberId, kind, value, swaps);
    }

    public String encode() {
        String encoded = kind.key() + SEPARATOR + value;
        if (weaponIdsBySlot.isEmpty()) {
            return encoded;
        }
        StringJoiner swaps = new StringJoiner(SWAP_SEPARATOR);
        new TreeMap<>(weaponIdsBySlot).forEach((slotId, weaponId) -> swaps.add(slotId + SLOT_SEPARATOR + weaponId));
        return encoded + SWAPS_SEPARATOR + swaps;
    }

    public static NpcAuditRepair decode(String memberId, String encoded) {
        int separator = encoded == null ? -1 : encoded.indexOf(SEPARATOR);
        if (separator <= 0 || separator == encoded.length() - 1) {
            return null;
        }
        Kind kind = EnumKeys.parse(Kind.class, encoded.substring(0, separator));
        if (kind == null) {
            return null;
        }
        String rest = encoded.substring(separator + 1);
        int swapsStart = rest.indexOf(SWAPS_SEPARATOR);
        if (swapsStart < 0) {
            return new NpcAuditRepair(memberId, kind, rest, Map.of());
        }
        Map<String, String> weaponIdsBySlot = new TreeMap<>();
        for (String swap : rest.substring(swapsStart + 1).split(SWAP_SEPARATOR)) {
            int slotEnd = swap.indexOf(SLOT_SEPARATOR);
            if (slotEnd > 0 && slotEnd < swap.length() - 1) {
                weaponIdsBySlot.put(swap.substring(0, slotEnd), swap.substring(slotEnd + 1));
            }
        }
        return new NpcAuditRepair(memberId, kind, rest.substring(0, swapsStart), weaponIdsBySlot);
    }
}
