package exiledsector.skills.shiptree;

import com.fs.starfarer.api.campaign.CargoAPI;
import exiledsector.items.custody.CargoRefund;
import exiledsector.skills.allocation.ReleasedNodes;

import java.util.List;

public record UnsocketedItems(List<String> itemIds, ReleasedNodes releasedNodes) implements CargoRefund {

    public UnsocketedItems {
        itemIds = List.copyOf(itemIds);
    }

    @Override
    public void refundTo(CargoAPI cargo) {
        releasedNodes.refundTo(cargo);
    }
}
