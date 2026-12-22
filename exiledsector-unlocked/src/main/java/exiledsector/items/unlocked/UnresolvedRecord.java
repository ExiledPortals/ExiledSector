package exiledsector.items.unlocked;

import exiledsector.items.Item;
import exiledsector.items.UnresolvedItem;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

record UnresolvedRecord(PrivateFitting<?> fitting, UnresolvedItem unresolved) {

    static Map<String, UnresolvedRecord> bySpecId(List<Item> items) {
        Map<String, UnresolvedRecord> recordsBySpecId = new LinkedHashMap<>();
        for (Item item : items) {
            if (item instanceof UnresolvedItem unresolved) {
                for (PrivateFitting<?> fitting : UnlockedFamilies.fittings()) {
                    if (fitting.specs().isPrivateId(unresolved.privateSpecId())) {
                        recordsBySpecId.put(unresolved.privateSpecId(), new UnresolvedRecord(fitting, unresolved));
                    }
                }
            }
        }
        return recordsBySpecId;
    }

    String specId() {
        return unresolved.privateSpecId();
    }

    String baseId() {
        return unresolved.baseSpecId();
    }

    String mountedOnShipId() {
        return unresolved.mountedOnShipId();
    }

    boolean registerSpec() {
        return fitting.registerSpec(fitting.specs().uidOf(specId()), baseId());
    }

    void unmount() {
        unresolved.keepFitting(baseId(), specId(), null);
    }
}
