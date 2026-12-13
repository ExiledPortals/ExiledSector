package exiledsector.skills.npc.identity;

import java.util.Map;

public enum NpcRangeBand {
    LONG("long_range"),
    CLOSE("close_range"),
    NONE(null);

    static final Map<NpcRangeBand, NpcRangeBand> OPPOSITE = Map.of(LONG, CLOSE, CLOSE, LONG);

    private final String npcTag;

    NpcRangeBand(String npcTag) {
        this.npcTag = npcTag;
    }

    public String npcTag() {
        return npcTag;
    }

    public NpcRangeBand opposite() {
        return OPPOSITE.getOrDefault(this, NONE);
    }
}
