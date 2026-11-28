package exiledsector.items.custody;

import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.listeners.ShipRecoveryListener;
import com.fs.starfarer.api.fleet.FleetMemberAPI;

import java.util.List;

public class SocketLossListener implements ShipRecoveryListener {

    @Override
    public void reportShipsRecovered(List<FleetMemberAPI> recoveredShips, InteractionDialogAPI dialog) {
        if (recoveredShips != null) {
            SocketCustody.recordRecovered(recoveredShips);
        }
    }
}
