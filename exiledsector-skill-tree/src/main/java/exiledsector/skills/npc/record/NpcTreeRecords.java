package exiledsector.skills.npc.record;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;

import java.util.Map;

public final class NpcTreeRecords {

    public static final String MEMORY_KEY = "$exiledSector_npcTrees";
    public static final String NOT_LEVELLED = "-";

    private NpcTreeRecords() {
    }

    public static Map<String, String> of(MemoryAPI memory) {
        return NpcMemberMemory.of(memory, MEMORY_KEY);
    }

    public static Map<String, String> peek(MemoryAPI memory) {
        return NpcMemberMemory.peek(memory, MEMORY_KEY);
    }

    public static boolean isLevelled(String treeRecord) {
        return treeRecord != null && treeRecord.startsWith(NpcTreeTag.PREFIX);
    }
}
