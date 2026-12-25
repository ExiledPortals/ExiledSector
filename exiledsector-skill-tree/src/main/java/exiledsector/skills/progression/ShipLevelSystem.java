package exiledsector.skills.progression;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.persistence.ShipSkillDataManager;

import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.FreeAllocations;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class ShipLevelSystem {

    private ShipLevelSystem() {
    }

    public static float awardXpToFleet(CampaignFleetAPI awardedFleet, float xpAmount) {
        if (awardedFleet == null) return 1f;
        List<ShipSkillData> shipRecords = new ArrayList<>();
        LevelCurve levelCurve = currentCurve();
        int topLevel = 0;
        for (FleetMemberAPI member : awardedFleet.getFleetData().getMembersListCopy()) {
            ShipSkillData shipData = ShipSkillDataManager.get(member.getId());
            shipRecords.add(shipData);
            topLevel = Math.max(topLevel, Math.min(shipData.getLevel(), levelCurve.maxLevel()));
        }

        Collection<SkillNode> allNodes = SkillTree.getAllNodes().values();
        float catchUpPerLevel = ShipLevelConfig.catchUpPerLevel();
        float catchUpCap = ShipLevelConfig.catchUpMaxMultiplier();
        float highestCatchUp = 1f;
        for (ShipSkillData shipData : shipRecords) {
            float catchUp = catchUpMultiplier(topLevel - shipData.getLevel(), catchUpPerLevel, catchUpCap);
            if (shipData.getLevel() < levelCurve.maxLevel()) {
                highestCatchUp = Math.max(highestCatchUp, catchUp);
            }
            awardXp(shipData, xpAmount * catchUp, levelCurve, allNodes);
        }
        return highestCatchUp;
    }

    public static void awardXpToMember(FleetMemberAPI member, float xpAmount) {
        awardXp(ShipSkillDataManager.get(member.getId()), xpAmount, currentCurve(), SkillTree.getAllNodes().values());
    }

    public static LevelCurve currentCurve() {
        return new LevelCurve(ShipLevelConfig.xpBase(), ShipLevelConfig.xpGrowth(), ShipLevelConfig.xpGrowthCutoffLevel(),
                ShipLevelConfig.xpGrowthRamp(), ShipLevelConfig.xpGrowthRampStartLevel(), ShipLevelConfig.maxLevel());
    }

    public static float difficultyMultiplier(float difficulty, float strength, float maxMultiplier) {
        if (!Float.isFinite(difficulty) || !Float.isFinite(strength) || !Float.isFinite(maxMultiplier)) {
            return 1f;
        }
        float difficultyBonus = Math.max(0f, difficulty - 1f) * Math.max(0f, strength);
        return Math.max(1f, Math.min(maxMultiplier, 1f + difficultyBonus));
    }

    public static float catchUpMultiplier(int levelsBehind, float perLevel, float maxMultiplier) {
        if (levelsBehind <= 0 || !Float.isFinite(perLevel) || !Float.isFinite(maxMultiplier)) {
            return 1f;
        }
        return Math.max(1f, Math.min(maxMultiplier, 1f + levelsBehind * Math.max(0f, perLevel)));
    }

    public static int levelFloor(int playerLevel, int floorPercent, int maxLevel) {
        int clampedFloorPercent = Math.max(0, Math.min(100, floorPercent));
        return Math.max(0, Math.min(maxLevel, playerLevel * clampedFloorPercent / 100));
    }

    public static boolean raiseToLevel(ShipSkillData shipData, int targetLevel, Collection<SkillNode> allNodes) {
        if (shipData.getLevel() >= targetLevel) return false;
        while (shipData.getLevel() < targetLevel) {
            levelUp(shipData, allNodes);
        }
        return true;
    }

    public static void awardXp(ShipSkillData shipData, float xpAmount, LevelCurve levelCurve,
                                Collection<SkillNode> allNodes) {
        if (shipData.getLevel() >= levelCurve.maxLevel() || !Float.isFinite(xpAmount)) return;

        shipData.addXp(xpAmount);
        while (shipData.getLevel() < levelCurve.maxLevel()) {
            float requiredXp = levelCurve.xpToReachNextLevel(shipData.getLevel());
            if (shipData.getXp() < requiredXp) break;

            shipData.subtractXp(requiredXp);
            levelUp(shipData, allNodes);
        }
    }

    private static void levelUp(ShipSkillData shipData, Collection<SkillNode> allNodes) {
        shipData.incrementLevel();
        if (shipData.isAutoAllocatingTemplate()) {
            shipData.bankLevelUpForTemplate();
        } else if (!FreeAllocations.convertMostRecentAllocation(shipData, allNodes)) {
            shipData.addFreeAllocation();
        }
    }

    public record LevelCurve(float xpBase, float xpGrowth, int growthCutoffLevel, float growthRamp, int growthRampStartLevel,
                             int maxLevel) {

        public float xpToReachNextLevel(int currentLevel) {
            int growingLevels = growthCutoffLevel <= 0 ? currentLevel : Math.min(currentLevel, growthCutoffLevel - 1);
            double requiredXp = xpBase;
            for (int level = 1; level <= growingLevels; level++) {
                requiredXp *= xpGrowth + growthRamp * Math.max(0, level - growthRampStartLevel + 1);
            }
            return (float) requiredXp;
        }
    }
}
