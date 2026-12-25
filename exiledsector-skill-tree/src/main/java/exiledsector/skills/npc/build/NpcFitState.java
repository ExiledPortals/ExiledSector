package exiledsector.skills.npc.build;

import exiledsector.skills.allocation.AllocationCheck;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillType;

record NpcFitState(AllocationCheck gate, boolean shieldInvested) {

    boolean allows(SkillNode node, SkillType option) {
        return gate.eligibility(node, option).allowed();
    }

    boolean allowsAllocating(SkillNode node, SkillType option) {
        return gate.allocation(node, option).allowed();
    }
}
