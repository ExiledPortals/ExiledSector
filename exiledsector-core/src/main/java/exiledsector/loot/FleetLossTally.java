package exiledsector.loot;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class FleetLossTally {

    private static final class FleetTotals {
        private float deploymentPoints;
        private float difficultyWeighted;
        private float shipLevelWeighted;
        private float itemQuantityWeighted;

        FleetLoss toLoss(FleetLootRules rules) {
            return new FleetLoss(deploymentPoints, difficultyWeighted / deploymentPoints, shipLevelWeighted / deploymentPoints, rules,
                    itemQuantityWeighted / deploymentPoints);
        }
    }

    private final Map<String, Float> deploymentPointsByFaction = new LinkedHashMap<>();
    private final Map<CampaignFleetAPI, FleetTotals> totalsByFleet = new LinkedHashMap<>();
    private final List<FleetLoss> engagementLossesAtRecordTime = new ArrayList<>();

    public void record(BattleEngagement engagement, Function<CampaignFleetAPI, FleetLootRules> rulesAtRecordTime) {
        engagement.deploymentPointsLostByFaction().forEach((factionId, deploymentPoints) ->
                deploymentPointsByFaction.merge(factionId, deploymentPoints, Float::sum));
        float cappedDifficulty = BattleLootRates.difficulty(engagement.difficultyMultiplier());
        engagement.lostEnemiesBySourceFleet().forEach((sourceFleet, members) -> {
            float engagementDeploymentPoints = 0f;
            float engagementShipLevelWeighted = 0f;
            float engagementItemQuantityWeighted = 0f;
            for (FleetMemberAPI member : members) {
                float deploymentPoints = member.getDeploymentPointsCost();
                if (deploymentPoints > 0f) {
                    float itemQuantityWeighted = deploymentPoints * LootSources.itemQuantityMult(sourceFleet, member);
                    engagementDeploymentPoints += deploymentPoints;
                    engagementItemQuantityWeighted += itemQuantityWeighted;
                    int shipLevel = FleetDifficulties.shipLevel(member);
                    FleetTotals totals = totalsByFleet.computeIfAbsent(sourceFleet, fleet -> new FleetTotals());
                    totals.deploymentPoints += deploymentPoints;
                    totals.difficultyWeighted += deploymentPoints * cappedDifficulty;
                    totals.shipLevelWeighted += deploymentPoints * shipLevel;
                    totals.itemQuantityWeighted += itemQuantityWeighted;
                    engagementShipLevelWeighted += deploymentPoints * shipLevel;
                }
            }
            FleetLootRules rules = rulesAtRecordTime.apply(sourceFleet);
            if (engagementDeploymentPoints > 0f) {
                engagementLossesAtRecordTime.add(new FleetLoss(engagementDeploymentPoints, cappedDifficulty,
                        engagementShipLevelWeighted / engagementDeploymentPoints, rules, engagementItemQuantityWeighted / engagementDeploymentPoints));
            }
        });
    }

    public Map<String, Float> deploymentPointsByFaction() {
        return deploymentPointsByFaction;
    }

    public String mostDefeatedFaction() {
        String mostDefeated = null;
        for (Map.Entry<String, Float> defeated : deploymentPointsByFaction.entrySet()) {
            if (mostDefeated == null || defeated.getValue() > deploymentPointsByFaction.get(mostDefeated)) {
                mostDefeated = defeated.getKey();
            }
        }
        return mostDefeated;
    }

    public List<FleetLoss> fleetLosses(Function<CampaignFleetAPI, FleetLootRules> currentRules) {
        List<FleetLoss> fleetLosses = new ArrayList<>(totalsByFleet.size());
        totalsByFleet.forEach((fleet, totals) -> fleetLosses.add(totals.toLoss(currentRules.apply(fleet))));
        return fleetLosses;
    }

    public List<FleetLoss> engagementLossesAtRecordTime() {
        return List.copyOf(engagementLossesAtRecordTime);
    }
}
