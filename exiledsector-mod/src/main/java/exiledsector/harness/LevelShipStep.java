package exiledsector.harness;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.effectsource.ShipTreeSync;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillTree;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.skills.progression.ShipLevelSystem;

import java.util.List;

final class LevelShipStep extends CampaignStep {

    private final String shipSelector;
    private final int level;

    LevelShipStep(String shipSelector, int level) {
        HarnessScenario.requirePositive("levelShip needs a level", level);
        this.shipSelector = shipSelector;
        this.level = level;
    }

    @Override
    public String name() {
        return "levelShip " + shipSelector + " to " + level;
    }

    @Override
    protected StepOutcome advanceInCampaign(StepContext context) {
        CampaignFleetAPI playerFleet = Global.getSector().getPlayerFleet();
        FleetMemberAPI member = ShipSelector.member(playerFleet, shipSelector);
        if (member == null) {
            return ShipSelector.noMatch(shipSelector);
        }
        int targetLevel = Math.min(level, ShipLevelConfig.maxLevel());
        ShipSkillData skillData = ShipSkillDataManager.get(member.getId());
        int levelBefore = skillData.getLevel();
        ShipTreeSync.fleetChanged(playerFleet);
        ShipLevelSystem.raiseToLevel(skillData, targetLevel, SkillTree.getAllNodes().values());
        ShipTreeSync.levelsChanged(playerFleet, List.of(member));
        return StepOutcome.passed(member.getShipName() + " went from level " + levelBefore + " to " + skillData.getLevel()
                + (targetLevel < level ? " (the level cap)" : ""));
    }
}
