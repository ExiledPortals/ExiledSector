package exiledsector.skills.skilleffect.logistics;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class ForgeSuppliesTest {

    private static final class FixedRoll extends Random {
        private final float roll;

        FixedRoll(float roll) {
            this.roll = roll;
        }

        @Override
        public float nextFloat() {
            return roll;
        }
    }

    private static CampaignFleetAPI fleet(float... contributions) {
        List<FleetMemberAPI> members = new ArrayList<>();
        for (float contribution : contributions) {
            members.add(FleetContributors.member(ForgeSupplies.CONTRIBUTION_KEY, contribution));
        }
        return FleetContributors.fleetOf(members);
    }

    @Test
    void theFleetSharesOfDefeatedDeploymentPointsAddUpAndTheFractionIsRolled() {
        CargoAPI loot = mock(CargoAPI.class);

        ForgeSupplies.addExtra(fleet(10f, 15f), loot, 90f, new FixedRoll(0.4f));

        verify(loot).addSupplies(23f);
    }

    @Test
    void nothingIsAddedWithoutTheEffectOrWithoutDefeatedShips() {
        CargoAPI loot = mock(CargoAPI.class);

        ForgeSupplies.addExtra(fleet(0f), loot, 90f, new FixedRoll(0f));
        ForgeSupplies.addExtra(fleet(10f), loot, 0f, new FixedRoll(0f));
        ForgeSupplies.addExtra(null, loot, 90f, new FixedRoll(0f));

        verify(loot, never()).addSupplies(anyFloat());
    }
}
