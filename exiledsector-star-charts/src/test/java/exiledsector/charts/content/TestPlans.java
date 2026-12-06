package exiledsector.charts.content;

import exiledsector.charts.content.ChartContentPlan.FleetRole;
import exiledsector.charts.content.ChartContentPlan.PlannedFleet;
import exiledsector.charts.content.ChartContentPlan.PlannedPoi;

public final class TestPlans {

    private TestPlans() {
    }

    public static long count(ChartContentPlan plan, FleetRole role) {
        return plan.fleets().stream().filter(fleet -> fleet.role() == role).count();
    }

    public static float fleetPoints(ChartContentPlan plan, FleetRole role) {
        float points = 0f;
        for (PlannedFleet fleet : plan.fleets()) {
            if (fleet.role() == role) {
                points += fleet.strength().combatPoints();
            }
        }
        return points;
    }

    public static float lootSpent(ChartContentPlan plan) {
        float spent = 0f;
        for (PlannedPoi planned : plan.pois()) {
            spent += planned.poi().cost();
        }
        return spent;
    }
}
