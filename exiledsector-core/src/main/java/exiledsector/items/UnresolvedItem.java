package exiledsector.items;

import exiledsector.items.doctrine.FrozenDoctrineNodes;
import exiledsector.items.modifier.RolledModifier;

import java.util.List;

public final class UnresolvedItem extends Item {

    private Integer chartTier;
    private Integer chartQuantity;
    private List<String> rolledNodeIds;
    private FrozenDoctrineNodes frozenDoctrineNodes;
    private String baseSpecId;
    private String privateSpecId;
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
        unresolved.keepFitting(baseSpecId, privateSpecId, mountedOnShipId);
    }

    public void keepFitting(String keptBaseSpecId, String keptPrivateSpecId, String keptMountedOnShipId) {
        baseSpecId = keptBaseSpecId;
        privateSpecId = keptPrivateSpecId;
        mountedOnShipId = keptMountedOnShipId;
    }

    public String baseSpecId() {
        return baseSpecId;
    }

    public String privateSpecId() {
        return privateSpecId;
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
