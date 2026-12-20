package exiledsector.items.unlocked;

import exiledsector.items.Item;
import exiledsector.items.modifier.RolledModifier;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

public abstract class UnlockedItem extends Item {

    private String mountedOnShipId;
    private List<StrippedMount> strippedMounts;

    protected UnlockedItem(String id, String definitionId, long seed, List<RolledModifier> explicitModifiers) {
        super(id, definitionId, seed, explicitModifiers);
    }

    protected UnlockedItem(Item source) {
        super(source);
        if (source instanceof UnlockedItem unlocked) {
            mountedOnShipId = unlocked.mountedOnShipId;
            strippedMounts = unlocked.strippedMounts;
        }
    }

    public abstract String baseId();

    public abstract String uid();

    public abstract PrivateFitting<?> fitting();

    public abstract UnlockedCatalogue catalogue();

    public abstract String tooltipHeaderKey();

    @Override
    public Color tooltipBorderColor() {
        return rarity().color();
    }

    public String specId() {
        return uid() == null ? null : fitting().family().specId(uid());
    }

    public String mountedOnShipId() {
        return mountedOnShipId;
    }

    public void mountOn(String shipId) {
        mountedOnShipId = shipId;
    }

    public void recordStripped(StrippedMount mount) {
        if (strippedMounts == null) {
            strippedMounts = new ArrayList<>();
        }
        strippedMounts.add(mount);
    }

    public List<StrippedMount> takeStrippedMounts() {
        List<StrippedMount> taken = strippedMounts == null ? List.of() : List.copyOf(strippedMounts);
        strippedMounts = null;
        return taken;
    }
}
