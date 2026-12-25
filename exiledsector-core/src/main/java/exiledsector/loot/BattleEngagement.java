package exiledsector.loot;

import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;

import exiledsector.fleet.FleetFactions;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.ToDoubleBiFunction;
import java.util.function.ToDoubleFunction;

public record BattleEngagement(Function<FleetMemberAPI, CampaignFleetAPI> sourceFleets, float difficultyMultiplier, float defeatedDeploymentPoints,
                               List<FleetMemberAPI> lostEnemies) {

    public BattleEngagement {
        sourceFleets = sourceFleets == null ? member -> null : sourceFleets;
        lostEnemies = lostEnemies == null ? List.of() : lostEnemies;
    }

    public BattleEngagement(BattleAPI battle, float difficultyMultiplier, float defeatedDeploymentPoints, List<FleetMemberAPI> lostEnemies) {
        this(battle == null ? null : battle::getSourceFleet, difficultyMultiplier, defeatedDeploymentPoints, lostEnemies);
    }

    public static BattleEngagement unfought(CampaignFleetAPI fleet, List<FleetMemberAPI> members) {
        return new BattleEngagement(member -> fleet, 1f, deploymentPoints(members), members);
    }

    public BattleEngagement fromItemDroppingFleets() {
        List<FleetMemberAPI> droppingItems = lostEnemies.stream()
                .filter(member -> member != null && LootSources.fleetLootRules(sourceFleetOf(member)).kind().dropsItems())
                .toList();
        return new BattleEngagement(sourceFleets, difficultyMultiplier, defeatedDeploymentPoints, droppingItems);
    }

    public CampaignFleetAPI sourceFleetOf(FleetMemberAPI member) {
        return member == null ? null : sourceFleets.apply(member);
    }

    public Map<CampaignFleetAPI, List<FleetMemberAPI>> lostEnemiesBySourceFleet() {
        Map<CampaignFleetAPI, List<FleetMemberAPI>> bySourceFleet = new LinkedHashMap<>();
        for (FleetMemberAPI member : lostEnemies) {
            if (member != null) {
                bySourceFleet.computeIfAbsent(sourceFleetOf(member), fleet -> new ArrayList<>()).add(member);
            }
        }
        return bySourceFleet;
    }

    public Map<String, Float> deploymentPointsLostByFaction() {
        return deploymentPointsLostByFaction(sourceFleet -> 1f, (sourceFleet, member) -> 1f);
    }

    public Map<String, Float> itemQuantityWeightedDeploymentPointsLostByFaction(ToDoubleFunction<CampaignFleetAPI> sourceFleetQuantity) {
        return deploymentPointsLostByFaction(sourceFleetQuantity, LootSources::itemQuantityMult);
    }

    private Map<String, Float> deploymentPointsLostByFaction(ToDoubleFunction<CampaignFleetAPI> sourceFleetWeight,
                                                             ToDoubleBiFunction<CampaignFleetAPI, FleetMemberAPI> memberWeight) {
        Map<String, Float> byFaction = new LinkedHashMap<>();
        lostEnemiesBySourceFleet().forEach((sourceFleet, members) -> {
            float fleetWeight = (float) sourceFleetWeight.applyAsDouble(sourceFleet);
            for (FleetMemberAPI member : members) {
                String factionId = FleetFactions.factionIdOf(member, sourceFleet);
                if (factionId != null) {
                    float weight = fleetWeight * (float) memberWeight.applyAsDouble(sourceFleet, member);
                    byFaction.merge(factionId, member.getDeploymentPointsCost() * weight, Float::sum);
                }
            }
        });
        return byFaction;
    }

    public Map<String, Float> deploymentPointsLostByFleetFaction() {
        Map<String, Float> byFaction = new LinkedHashMap<>();
        lostEnemiesBySourceFleet().forEach((sourceFleet, members) -> {
            String factionId = FleetFactions.realFactionIdOf(sourceFleet);
            if (factionId != null) {
                byFaction.merge(factionId, deploymentPoints(members), Float::sum);
            }
        });
        return byFaction;
    }

    public static float deploymentPoints(List<FleetMemberAPI> members) {
        float total = 0f;
        for (FleetMemberAPI member : members) {
            total += member.getDeploymentPointsCost();
        }
        return total;
    }
}
