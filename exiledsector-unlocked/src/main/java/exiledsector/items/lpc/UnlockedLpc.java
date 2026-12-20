package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemTraits;
import exiledsector.items.ItemType;
import exiledsector.items.UnresolvedItem;
import exiledsector.items.modifier.CorruptionTier;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.name.ItemName;
import exiledsector.items.unlocked.UnlockedItem;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierLine;
import exiledsector.modifiers.ScaleContext;

import java.util.List;

public final class UnlockedLpc extends UnlockedItem {

    private String baseWingId;
    private String lpcUid;

    UnlockedLpc(String id, String definitionId, long seed, List<RolledModifier> explicitModifiers) {
        super(id, definitionId, seed, explicitModifiers);
    }

    UnlockedLpc(Item source) {
        super(source);
        if (source instanceof UnlockedLpc lpc) {
            baseWingId = lpc.baseWingId;
            lpcUid = lpc.lpcUid;
        } else if (source instanceof UnresolvedItem unresolved) {
            baseWingId = unresolved.baseWingId();
            lpcUid = unresolved.lpcUid();
            mountOn(unresolved.mountedOnShipId());
        }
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
    public UnlockedLpcFitting fitting() {
        return UnlockedLpcFitting.INSTANCE;
    }

    @Override
    public UnlockedLpcCatalogue catalogue() {
        return UnlockedLpcCatalogue.INSTANCE;
    }

    @Override
    public String tooltipHeaderKey() {
        return "unlockedLpc.tooltip.header";
    }

    void bind(String boundBaseWingId, String boundLpcUid) {
        baseWingId = boundBaseWingId;
        lpcUid = boundLpcUid;
    }

    @Override
    public void applyTraits(ItemTraits traits) {
        super.applyTraits(traits);
        if (traits.baseSpecId() != null) {
            baseWingId = traits.baseSpecId();
        }
    }

    @Override
    public ItemDefinition definition() {
        return LpcModifierPool.forBaseWing(super.definition(), baseWingId);
    }

    @Override
    public ScaleContext scaleContext(HullSize hullSize) {
        return ScaleContext.NONE;
    }

    @Override
    public ItemTraits traits() {
        return super.traits().withBaseSpecId(baseWingId);
    }

    @Override
    public void copyTraitsFrom(Item source) {
        if (source instanceof UnlockedLpc lpc) {
            baseWingId = lpc.baseWingId;
            lpcUid = lpc.lpcUid;
            mountOn(lpc.mountedOnShipId());
        }
    }

    @Override
    public Item mirrorAs(String copyId) {
        Item copy = super.mirrorAs(copyId);
        if (copy instanceof UnlockedLpc lpcCopy) {
            lpcCopy.lpcUid = UnlockedLpcSpecs.newUid();
            lpcCopy.mountOn(null);
            lpcCopy.takeStrippedMounts();
        }
        return copy;
    }

    @Override
    public void keepWhenUnresolved(UnresolvedItem unresolved) {
        unresolved.keepLpc(baseWingId, lpcUid, mountedOnShipId());
    }

    @Override
    public Modifier implicitModifier(String modifierId) {
        return UnlockedLpcImplicits.byId(modifierId);
    }

    @Override
    public ModifierLine implicitLine(String effectName) {
        return UnlockedLpcImplicits.line(effectName);
    }

    @Override
    public List<Modifier> implicitCorruptionPool() {
        FighterWingSpecAPI baseSpec = UnlockedLpcSpecs.baseSpec(baseWingId);
        return UnlockedLpcImplicits.corruptionPool().stream().filter(implicit -> LpcModifierPool.canRollImplicit(implicit, baseSpec)).toList();
    }

    @Override
    public CorruptionTier implicitCorruptionTier(String modifierId) {
        return UnlockedLpcImplicits.tierOf(modifierId);
    }

    @Override
    public ItemName displayName() {
        ItemName rendered = super.displayName();
        if (rendered.rarity() == ItemRarity.UNIQUE) {
            return rendered;
        }
        FighterWingSpecAPI baseSpec = UnlockedLpcSpecs.baseSpec(baseWingId);
        return baseSpec == null ? rendered : new ItemName(UnlockedLpcSpecs.modifiedName(baseSpec.getWingName()), null, rendered.rarity());
    }

    @Override
    public String iconPath() {
        FighterWingSpecAPI baseSpec = UnlockedLpcSpecs.baseSpec(baseWingId);
        ShipVariantAPI fighterVariant = baseSpec == null ? null : baseSpec.getVariant();
        String spritePath = fighterVariant == null || fighterVariant.getHullSpec() == null ? null : fighterVariant.getHullSpec().getSpriteName();
        return spritePath == null || spritePath.isEmpty() ? ItemDefinition.FALLBACK_ICON : spritePath;
    }
}
