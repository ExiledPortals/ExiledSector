package exiledsector.charts.officer.scar;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import exiledsector.data.LastDecoded;
import exiledsector.data.TextCodec;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ScarMemory {

    public static final String FLAGSHIP_ID_KEY = "$exiledSector_scarFlagshipId";
    public static final String SCARS_KEY = "$exiledSector_scars";
    public static final String RUN_SCARS_KEY = "$exiledSector_runScars";
    public static final String RUN_FLAGSHIP_ID_KEY = "$exiledSector_runScarFlagshipId";
    private static final String ENTRY_SEPARATOR = ";";
    private static final String STACK_SEPARATOR = ":";

    private static final LastDecoded<String, Map<String, Integer>> DECODED_SCARS = new LastDecoded<>(ScarMemory::parse);
    private static final LastDecoded<FleetScarTexts, Map<String, Integer>> FLEET_SCARS = new LastDecoded<>(
            texts -> merged(parse(texts.officerEncoded()), parse(texts.runEncoded())));

    private record FleetScarTexts(String officerEncoded, String runEncoded) {
    }

    private ScarMemory() {
    }

    static void write(MemoryAPI memory, String flagshipMemberId, Map<String, Integer> scars) {
        memory.set(FLAGSHIP_ID_KEY, flagshipMemberId);
        writeEncoded(memory, SCARS_KEY, scars);
    }

    static void writeRunScars(MemoryAPI memory, String flagshipMemberId, Map<String, Integer> runScars) {
        memory.set(RUN_FLAGSHIP_ID_KEY, flagshipMemberId);
        writeEncoded(memory, RUN_SCARS_KEY, runScars);
    }

    private static void writeEncoded(MemoryAPI memory, String key, Map<String, Integer> scars) {
        String encoded = encode(scars);
        if (encoded.isEmpty()) {
            memory.unset(key);
        } else {
            memory.set(key, encoded);
        }
    }

    public static String flagshipId(MemoryAPI memory) {
        return memory != null && memory.get(FLAGSHIP_ID_KEY) instanceof String flagshipId ? flagshipId : null;
    }

    public static String runFlagshipId(MemoryAPI memory) {
        return memory != null && memory.get(RUN_FLAGSHIP_ID_KEY) instanceof String flagshipId ? flagshipId : null;
    }

    static String encodedScars(MemoryAPI memory) {
        return encoded(memory, SCARS_KEY);
    }

    private static String encoded(MemoryAPI memory, String key) {
        return memory != null && memory.get(key) instanceof String encoded ? encoded : null;
    }

    public static Map<String, Integer> scars(MemoryAPI memory) {
        return decode(encodedScars(memory));
    }

    public static Map<String, Integer> runScars(MemoryAPI memory) {
        return decode(encoded(memory, RUN_SCARS_KEY));
    }

    public static Map<String, Integer> fleetScars(MemoryAPI memory) {
        return FLEET_SCARS.decoded(new FleetScarTexts(encodedScars(memory), encoded(memory, RUN_SCARS_KEY)));
    }

    private static Map<String, Integer> merged(Map<String, Integer> officerScars, Map<String, Integer> runScars) {
        if (runScars.isEmpty() || officerScars.isEmpty()) {
            return runScars.isEmpty() ? officerScars : runScars;
        }
        Map<String, Integer> merged = new LinkedHashMap<>(officerScars);
        runScars.forEach((scarId, stacks) -> merged.merge(scarId, stacks, Integer::sum));
        return Collections.unmodifiableMap(merged);
    }

    static String encode(Map<String, Integer> scars) {
        if (scars == null) {
            return "";
        }
        Map<String, Integer> written = new LinkedHashMap<>(scars);
        written.entrySet().removeIf(scar -> scar.getKey() == null || scar.getKey().isEmpty() || scar.getValue() == null || scar.getValue() <= 0);
        return TextCodec.encodeMap(written, ENTRY_SEPARATOR, STACK_SEPARATOR);
    }

    static Map<String, Integer> decode(String encoded) {
        return encoded == null || encoded.isEmpty() ? Map.of() : DECODED_SCARS.decoded(encoded);
    }

    private static Map<String, Integer> parse(String encoded) {
        if (encoded == null || encoded.isEmpty()) {
            return Map.of();
        }
        Map<String, Integer> scars = new LinkedHashMap<>();
        TextCodec.forEachEntry(encoded, ENTRY_SEPARATOR, STACK_SEPARATOR, TextCodec.KeyEnd.LAST_SEPARATOR, (scarId, stacksText) -> {
            int stacks = stacks(stacksText.trim());
            if (stacks > 0) {
                scars.merge(scarId.trim(), stacks, Integer::sum);
            }
        });
        return Collections.unmodifiableMap(scars);
    }

    private static int stacks(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
