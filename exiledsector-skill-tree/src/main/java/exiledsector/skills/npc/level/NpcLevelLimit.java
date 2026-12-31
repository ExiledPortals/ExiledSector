package exiledsector.skills.npc.level;

public record NpcLevelLimit(int cap, int flagshipLevels, Integer fixedLevel) {

    public static final NpcLevelLimit UNCAPPED = capped(Integer.MAX_VALUE, 0);

    public static NpcLevelLimit capped(int cap, int flagshipLevels) {
        return new NpcLevelLimit(cap, flagshipLevels, null);
    }

    public static NpcLevelLimit fixedAt(int level) {
        return new NpcLevelLimit(level, 0, level);
    }

    public boolean isFixed() {
        return fixedLevel != null;
    }

    public int nodeCount(int rolledLevel, int maxNodes, boolean flagship) {
        int bonusLevels = flagship ? flagshipLevels : 0;
        return Math.min(rolledLevel + bonusLevels, Math.min(cap, maxNodes));
    }
}
