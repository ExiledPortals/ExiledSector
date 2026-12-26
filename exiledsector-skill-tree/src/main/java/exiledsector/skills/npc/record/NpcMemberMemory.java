package exiledsector.skills.npc.record;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;

import java.util.HashMap;
import java.util.Map;

public final class NpcMemberMemory {

    private NpcMemberMemory() {
    }

    // fleet memory is a raw Object store; these keys are only ever written as a HashMap<String, String>
    @SuppressWarnings("unchecked")
    public static Map<String, String> of(MemoryAPI fleetMemory, String memoryKey) {
        Object storedValues = fleetMemory.get(memoryKey);
        if (storedValues instanceof Map<?, ?>) {
            return (Map<String, String>) storedValues;
        }
        Map<String, String> valuesByMemberId = new HashMap<>();
        fleetMemory.set(memoryKey, valuesByMemberId);
        return valuesByMemberId;
    }

    // same raw Object store as of(); read without creating the map
    @SuppressWarnings("unchecked")
    public static Map<String, String> peek(MemoryAPI fleetMemory, String memoryKey) {
        Object storedValues = fleetMemory == null ? null : fleetMemory.get(memoryKey);
        return storedValues instanceof Map<?, ?> ? (Map<String, String>) storedValues : Map.of();
    }

    public static String peek(MemoryAPI fleetMemory, String memoryKey, String memberId) {
        return peek(fleetMemory, memoryKey).get(memberId);
    }

    public static void forget(MemoryAPI fleetMemory, String memoryKey, String memberId) {
        Map<String, String> valuesByMemberId = peek(fleetMemory, memoryKey);
        if (!valuesByMemberId.isEmpty()) {
            valuesByMemberId.remove(memberId);
        }
    }
}
