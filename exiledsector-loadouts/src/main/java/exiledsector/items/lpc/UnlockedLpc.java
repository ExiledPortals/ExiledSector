package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.unlocked.UnlockedCatalogue;
import exiledsector.items.unlocked.UnlockedItem;
import exiledsector.items.modifier.ScaleContext;

import java.util.List;

public final class UnlockedLpc extends UnlockedItem {

    private String baseWingId;
    private String lpcUid;

    UnlockedLpc(String id, String definitionId, long seed, List<RolledModifier> explicitModifiers) {
        super(id, definitionId, seed, explicitModifiers);
    }

    UnlockedLpc(Item source) {
        super(source);
        copyBinding(source);
    }

    @Override
    public ItemType type() {
        return ItemType.LPC;
    }

    public String baseWingId() {
        return baseWingId;
    }

    public String lpcUid() {
        return lpcUid;
    }

    @Override
    public String baseId() {
        return baseWingId;
    }

    @Override
    public String uid() {
        return lpcUid;
    }

    @Override
    protected void bind(String boundBaseWingId, String boundLpcUid) {
        baseWingId = boundBaseWingId;
        lpcUid = boundLpcUid;
    }

    @Override
    public UnlockedLpcFitting fitting() {
        return UnlockedLpcFitting.INSTANCE;
    }

    @Override
    public UnlockedCatalogue catalogue() {
        return UnlockedLpcs.CATALOGUE;
    }

    @Override
    public String tooltipHeaderKey() {
        return "unlockedLpc.tooltip.header";
    }

    @Override
    protected String rolledName() {
        FighterWingSpecAPI baseSpec = UnlockedLpcSpecs.baseSpec(baseWingId);
        return baseSpec == null ? null : UnlockedLpcSpecs.modifiedName(baseSpec.getWingName());
    }

    @Override
    public ScaleContext scaleContext(HullSize hullSize) {
        return ScaleContext.NONE;
    }

    @Override
    public String iconPath() {
        FighterWingSpecAPI baseSpec = UnlockedLpcSpecs.baseSpec(baseWingId);
        ShipVariantAPI fighterVariant = baseSpec == null ? null : baseSpec.getVariant();
        String spritePath = fighterVariant == null || fighterVariant.getHullSpec() == null ? null : fighterVariant.getHullSpec().getSpriteName();
        return spritePath == null || spritePath.isEmpty() ? ItemDefinition.FALLBACK_ICON : spritePath;
    }
}
