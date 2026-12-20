package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemTraits;
import exiledsector.items.ItemType;
import exiledsector.items.UnresolvedItem;
import exiledsector.items.modifier.CorruptionTier;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.name.ItemName;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierLine;
import exiledsector.modifiers.ScaleContext;

import java.util.ArrayList;
import java.util.List;

public final class UnlockedWeapon extends Item {

    private String baseWeaponId;
    private String weaponUid;
    private String mountedOnShipId;
    private List<StrippedMount> strippedMounts;

    UnlockedWeapon(String id, String definitionId, long seed, List<RolledModifier> explicitModifiers) {
        super(id, definitionId, seed, explicitModifiers);
    }

    UnlockedWeapon(Item source) {
        super(source);
        if (source instanceof UnlockedWeapon weapon) {
            baseWeaponId = weapon.baseWeaponId;
            weaponUid = weapon.weaponUid;
            mountedOnShipId = weapon.mountedOnShipId;
            strippedMounts = weapon.strippedMounts;
        } else if (source instanceof UnresolvedItem unresolved) {
            baseWeaponId = unresolved.baseWeaponId();
            weaponUid = unresolved.weaponUid();
            mountedOnShipId = unresolved.mountedOnShipId();
        }
    }

    @Override
    public ItemType type() {
        return ItemType.WEAPON;
    }

    public String baseWeaponId() {
        return baseWeaponId;
    }

    public String weaponUid() {
        return weaponUid;
    }

    public String specId() {
        return weaponUid == null ? null : UnlockedWeaponSpecs.specId(weaponUid);
    }

    public String mountedOnShipId() {
        return mountedOnShipId;
    }

    void bind(String boundBaseWeaponId, String boundWeaponUid) {
        baseWeaponId = boundBaseWeaponId;
        weaponUid = boundWeaponUid;
    }

    void mountOn(String shipId) {
        mountedOnShipId = shipId;
    }

    void recordStripped(StrippedMount mount) {
        if (strippedMounts == null) {
            strippedMounts = new ArrayList<>();
        }
        strippedMounts.add(mount);
    }

    List<StrippedMount> takeStrippedMounts() {
        List<StrippedMount> taken = strippedMounts == null ? List.of() : List.copyOf(strippedMounts);
        strippedMounts = null;
        return taken;
    }

    @Override
    public void applyTraits(ItemTraits traits) {
        super.applyTraits(traits);
        if (traits.baseWeaponId() != null) {
            baseWeaponId = traits.baseWeaponId();
        }
    }

    @Override
    public ItemDefinition definition() {
        return WeaponModifierPool.forBaseWeapon(super.definition(), baseWeaponId);
    }

    @Override
    public ScaleContext scaleContext(HullSize hullSize) {
        WeaponSpecAPI baseSpec = UnlockedWeaponSpecs.baseSpec(baseWeaponId);
        return baseSpec == null ? super.scaleContext(hullSize) : ScaleContext.ofWeaponSize(baseSpec.getSize());
    }

    @Override
    public ItemTraits traits() {
        return super.traits().withBaseWeaponId(baseWeaponId);
    }

    @Override
    public void copyTraitsFrom(Item source) {
        if (source instanceof UnlockedWeapon weapon) {
            baseWeaponId = weapon.baseWeaponId;
            weaponUid = weapon.weaponUid;
            mountedOnShipId = weapon.mountedOnShipId;
        }
    }

    @Override
    public Item mirrorAs(String copyId) {
        Item copy = super.mirrorAs(copyId);
        if (copy instanceof UnlockedWeapon weaponCopy) {
            weaponCopy.weaponUid = UnlockedWeaponSpecs.newUid();
            weaponCopy.mountedOnShipId = null;
            weaponCopy.strippedMounts = null;
        }
        return copy;
    }

    @Override
    public void keepWhenUnresolved(UnresolvedItem unresolved) {
        unresolved.keepWeapon(baseWeaponId, weaponUid, mountedOnShipId);
    }

    @Override
    public Modifier implicitModifier(String modifierId) {
        return UnlockedWeaponImplicits.byId(modifierId);
    }

    @Override
    public ModifierLine implicitLine(String effectName) {
        return UnlockedWeaponImplicits.line(effectName);
    }

    @Override
    public List<Modifier> implicitCorruptionPool() {
        WeaponSpecAPI baseSpec = UnlockedWeaponSpecs.baseSpec(baseWeaponId);
        return UnlockedWeaponImplicits.corruptionPool().stream().filter(implicit -> WeaponModifierPool.canRollImplicit(implicit, baseSpec)).toList();
    }

    @Override
    public CorruptionTier implicitCorruptionTier(String modifierId) {
        return UnlockedWeaponImplicits.tierOf(modifierId);
    }

    @Override
    public ItemName displayName() {
        ItemName rendered = super.displayName();
        if (rendered.rarity() == ItemRarity.UNIQUE) {
            return rendered;
        }
        WeaponSpecAPI baseSpec = UnlockedWeaponSpecs.baseSpec(baseWeaponId());
        return baseSpec == null ? rendered : new ItemName(baseSpec.getWeaponName(), null, rendered.rarity());
    }

    @Override
    public String iconPath() {
        WeaponSpecAPI baseSpec = UnlockedWeaponSpecs.baseSpec(baseWeaponId());
        String spritePath = baseSpec == null ? null : baseSpec.getTurretSpriteName();
        return spritePath == null || spritePath.isEmpty() ? ItemDefinition.FALLBACK_ICON : spritePath;
    }
}
