package exiledsector.harness;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.util.Misc;

import java.util.ArrayList;
import java.util.List;

final class SurveyPlanetsStep extends CampaignStep {

    @Override
    public String name() {
        return "surveyPlanets";
    }

    @Override
    protected StepOutcome advanceInCampaign(StepContext context) {
        List<String> surveyed = new ArrayList<>();
        for (PlanetAPI planet : Global.getSector().getPlayerFleet().getContainingLocation().getPlanets()) {
            if (planet.getMarket() != null && !planet.isStar()) {
                Misc.setFullySurveyed(planet.getMarket(), null, false);
                surveyed.add(planet.getName());
            }
        }
        return StepOutcome.passed("fully surveyed " + surveyed.size() + " planets: " + String.join(", ", surveyed));
    }
}
