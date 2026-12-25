package exiledsector.items.unlocked;

import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemTraits;
import exiledsector.items.UnresolvedItem;
import exiledsector.items.modifier.CorruptionTier;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.name.ItemName;
import exiledsector.items.modifier.Modifier;
import exiledsector.items.modifier.ModifierLine;
import exiledsector.items.unlocked.spec.PrivateSpecs;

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
        } else if (source instanceof UnresolvedItem unresolved) {
            mountedOnShipId = unresolved.mountedOnShipId();
        }
    }

    public abstract String baseId();

    public abstract String uid();

    protected abstract void bind(String boundBaseId, String boundUid);

    public abstract PrivateFitting<?> fitting();

    public abstract UnlockedCatalogue catalogue();

    public abstract String tooltipHeaderKey();

    protected abstract String rolledName();

    protected final void copyBinding(Item source) {
        if (getClass().isInstance(source)) {
            UnlockedItem original = (UnlockedItem) source;
            bind(original.baseId(), original.uid());
        } else if (source instanceof UnresolvedItem unresolved) {
            bind(unresolved.baseSpecId(), fitting().specs().uidOf(unresolved.privateSpecId()));
        }
    }

    @Override
    public Color tooltipBorderColor() {
        return rarity().color();
    }

    public String specId() {
        return uid() == null ? null : fitting().specs().specId(uid());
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

    @Override
    public void applyTraits(ItemTraits traits) {
        super.applyTraits(traits);
        if (traits.baseSpecId() != null) {
            bind(traits.baseSpecId(), uid());
        }
    }

    @Override
    public ItemDefinition definition() {
        return catalogue().forBase(super.definition(), baseId());
    }

    @Override
    public ItemTraits traits() {
        return super.traits().withBaseSpecId(baseId());
    }

    @Override
    public void copyTraitsFrom(Item source) {
        if (getClass().isInstance(source)) {
            copyBinding(source);
            mountOn(((UnlockedItem) source).mountedOnShipId());
        }
    }

    @Override
    public Item mirrorAs(String copyId) {
        Item copy = super.mirrorAs(copyId);
        if (copy instanceof UnlockedItem unlockedCopy) {
            unlockedCopy.bind(unlockedCopy.baseId(), PrivateSpecs.newUid());
            unlockedCopy.mountOn(null);
            unlockedCopy.takeStrippedMounts();
        }
        return copy;
    }

    @Override
    public void keepWhenUnresolved(UnresolvedItem unresolved) {
        unresolved.keepFitting(baseId(), specId(), mountedOnShipId());
    }

    @Override
    public Modifier implicitModifier(String modifierId) {
        return catalogue().implicits().byId(modifierId);
    }

    @Override
    public ModifierLine implicitLine(String effectName) {
        return catalogue().implicits().line(effectName);
    }

    @Override
    public List<Modifier> implicitCorruptionPool() {
        return catalogue().corruptionImplicits(baseId());
    }

    @Override
    public CorruptionTier implicitCorruptionTier(String modifierId) {
        return catalogue().implicits().tierOf(modifierId);
    }

    @Override
    public ItemName displayName() {
        ItemName rendered = super.displayName();
        String rolledName = rendered.rarity() == ItemRarity.UNIQUE ? null : rolledName();
        return rolledName == null ? rendered : new ItemName(rolledName, null, rendered.rarity());
    }
}
