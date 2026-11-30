package exiledsector.skills.npc.scoring;

import exiledsector.skills.SkillTier;

public final class NpcGoalTier {

    private NpcGoalTier() {
    }

    public static boolean isGoal(SkillTier tier) {
        return tier == SkillTier.NOTABLE || tier == SkillTier.KEYSTONE;
    }
}
