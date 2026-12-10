package exiledsector.harness;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;

import java.util.List;

final class ShipSelector {

    static final String FLAGSHIP = "flagship";

    private ShipSelector() {
    }

    static FleetMemberAPI member(CampaignFleetAPI fleet, String selector) {
        if (FLAGSHIP.equalsIgnoreCase(selector)) {
            return fleet.getFlagship();
        }
        List<FleetMemberAPI> members = fleet.getFleetData().getMembersListCopy();
        if (selector.chars().allMatch(Character::isDigit) && !selector.isEmpty()) {
            int index = Integer.parseInt(selector);
            return index < members.size() ? members.get(index) : null;
        }
        for (FleetMemberAPI candidate : members) {
            String hullId = candidate.getHullSpec().getHullId();
            String baseHullId = candidate.getHullSpec().getBaseHullId();
            if (selector.equals(hullId) || selector.equals(baseHullId) || selector.equalsIgnoreCase(candidate.getShipName())) {
                return candidate;
            }
        }
        return null;
    }

    static StepOutcome noMatch(String selector) {
        return StepOutcome.failed("no fleet member matches \"" + selector + "\"; use flagship, a fleet index, a hull id or a ship name");
    }
}
