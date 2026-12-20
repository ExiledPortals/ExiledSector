package exiledsector.items;

import exiledsector.items.doctrine.FrozenDoctrineNodes;
import exiledsector.items.modifier.RolledModifier;

import java.util.List;

public final class UnresolvedItem extends Item {

    private Integer chartTier;
    private Integer chartQuantity;
    private List<String> rolledNodeIds;
    private FrozenDoctrineNodes frozenDoctrineNodes;
    private String baseWeaponId;
    private String weaponUid;
    private String baseWingId;
    private String lpcUid;
    private String mountedOnShipId;

    public UnresolvedItem(String id, String definitionId, long seed, List<RolledModifier> explicitModifiers) {
        super(id, definitionId, seed, explicitModifiers);
    }

    public UnresolvedItem(Item source) {
        super(source);
        source.keepWhenUnresolved(this);
    }

    @Override
    public void keepWhenUnresolved(UnresolvedItem unresolved) {
        unresolved.keepChart(chartTier, chartQuantity);
        unresolved.keepRolledNodeIds(rolledNodeIds);
        unresolved.keepFrozenDoctrineNodes(frozenDoctrineNodes);
        unresolved.keepWeapon(baseWeaponId, weaponUid, mountedOnShipId);
        unresolved.keepLpc(baseWingId, lpcUid, mountedOnShipId);
    }

    public void keepWeapon(String keptBaseWeaponId, String keptWeaponUid, String keptMountedOnShipId) {
        baseWeaponId = keptBaseWeaponId;
        weaponUid = keptWeaponUid;
        mountedOnShipId = keptMountedOnShipId;
    }

    public void keepLpc(String keptBaseWingId, String keptLpcUid, String keptMountedOnShipId) {
        baseWingId = keptBaseWingId;
        lpcUid = keptLpcUid;
        if (keptLpcUid != null || mountedOnShipId == null) {
            mountedOnShipId = keptMountedOnShipId;
        }
    }

    public String baseWingId() {
        return baseWingId;
    }

    public String lpcUid() {
        return lpcUid;
    }

    public String baseWeaponId() {
        return baseWeaponId;
    }

    public String weaponUid() {
        return weaponUid;
    }

    public String mountedOnShipId() {
        return mountedOnShipId;
    }

    public void keepChart(Integer tier, Integer quantity) {
        chartTier = tier;
        chartQuantity = quantity;
    }

    public void keepRolledNodeIds(List<String> nodeIds) {
        rolledNodeIds = nodeIds;
    }

    public void keepFrozenDoctrineNodes(FrozenDoctrineNodes kept) {
        frozenDoctrineNodes = kept;
    }

    @Override
    public ItemType type() {
        return null;
    }

    public int chartTier(int fallback) {
        return chartTier == null ? fallback : chartTier;
    }

    public int chartQuantity(int fallback) {
        return chartQuantity == null ? fallback : chartQuantity;
    }

    public List<String> rolledNodeIds() {
        return rolledNodeIds;
    }

    public FrozenDoctrineNodes frozenDoctrineNodes() {
        return frozenDoctrineNodes;
    }
}
