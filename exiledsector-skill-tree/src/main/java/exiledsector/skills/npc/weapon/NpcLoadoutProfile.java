package exiledsector.skills.npc.weapon;

public record NpcLoadoutProfile(NpcRoleProfile mountWeightedScores, float countedMountWeight, float totalMountWeight) {

    public static final NpcLoadoutProfile NONE = new NpcLoadoutProfile(NpcRoleProfile.NONE, 0f, 0f);

    public NpcLoadoutProfile {
        mountWeightedScores = mountWeightedScores == null ? NpcRoleProfile.NONE : mountWeightedScores;
    }

    public NpcRoleProfile profile() {
        return totalMountWeight <= 0f ? NpcRoleProfile.NONE : mountWeightedScores.scaled(1f / totalMountWeight);
    }

    public NpcRoleProfile countedProfile() {
        return countedMountWeight <= 0f ? NpcRoleProfile.NONE : mountWeightedScores.scaled(1f / countedMountWeight);
    }

    public float countedShare() {
        return totalMountWeight <= 0f ? 0f : countedMountWeight / totalMountWeight;
    }

    public NpcLoadoutProfile plus(NpcLoadoutProfile other) {
        return new NpcLoadoutProfile(mountWeightedScores.plus(other.mountWeightedScores), countedMountWeight + other.countedMountWeight,
                totalMountWeight + other.totalMountWeight);
    }
}
