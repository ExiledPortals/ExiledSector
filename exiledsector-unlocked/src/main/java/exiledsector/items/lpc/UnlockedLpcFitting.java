package exiledsector.items.lpc;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import exiledsector.items.UnresolvedItem;
import exiledsector.items.unlocked.PrivateFitting;
import exiledsector.items.unlocked.PrivateSpecFamily;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class UnlockedLpcFitting implements PrivateFitting<UnlockedLpc> {

    public static final UnlockedLpcFitting INSTANCE = new UnlockedLpcFitting();

    private UnlockedLpcFitting() {
    }

    @Override
    public PrivateSpecFamily<FighterWingSpecAPI, UnlockedLpc> family() {
        return UnlockedLpcSpecs.FAMILY;
    }

    @Override
    public Class<UnlockedLpc> itemClass() {
        return UnlockedLpc.class;
    }

    @Override
    public Map<String, String> fittedIdsBySlot(ShipVariantAPI variant) {
        Map<String, String> wingIdsByIndex = new LinkedHashMap<>();
        List<String> wingIds = variant.getWings();
        for (int wingIndex = 0; wingIds != null && wingIndex < wingIds.size(); wingIndex++) {
            String wingId = variant.getWingId(wingIndex);
            if (wingId != null) {
                wingIdsByIndex.put(slotKey(wingIndex), wingId);
            }
        }
        return wingIdsByIndex;
    }

    @Override
    public String fittedId(ShipVariantAPI variant, String slotId) {
        int wingIndex = wingIndex(slotId);
        return wingIndex < 0 ? null : variant.getWingId(wingIndex);
    }

    @Override
    public void fit(ShipVariantAPI variant, String slotId, String specId) {
        int wingIndex = wingIndex(slotId);
        if (wingIndex >= 0) {
            variant.setWingId(wingIndex, specId);
        }
    }

    @Override
    public void clear(ShipVariantAPI variant, String slotId) {
        int wingIndex = wingIndex(slotId);
        if (wingIndex >= 0) {
            variant.setWingId(wingIndex, null);
        }
    }

    @Override
    public String tokenId(CargoStackAPI stack) {
        return stack != null && stack.isFighterWingStack() && stack.getData() instanceof String wingId ? wingId : null;
    }

    @Override
    public void lend(CargoAPI cargo, String specId) {
        cargo.addFighters(specId, 1);
    }

    @Override
    public String unresolvedUid(UnresolvedItem unresolved) {
        return unresolved.lpcUid();
    }

    @Override
    public String unresolvedBaseId(UnresolvedItem unresolved) {
        return unresolved.baseWingId();
    }

    @Override
    public String unresolvedMountedOnShipId(UnresolvedItem unresolved) {
        return unresolved.mountedOnShipId();
    }

    @Override
    public void keepUnresolved(UnresolvedItem unresolved, String mountedOnShipId) {
        unresolved.keepLpc(unresolved.baseWingId(), unresolved.lpcUid(), mountedOnShipId);
    }

    static String slotKey(int wingIndex) {
        return Integer.toString(wingIndex);
    }

    static int wingIndex(String slotKey) {
        try {
            return slotKey == null ? -1 : Integer.parseInt(slotKey);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
