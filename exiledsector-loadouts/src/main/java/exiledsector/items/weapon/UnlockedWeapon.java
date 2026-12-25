package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.unlocked.UnlockedCatalogue;
import exiledsector.items.unlocked.UnlockedItem;
import exiledsector.items.modifier.ModifierEffects;
import exiledsector.items.modifier.ScaleContext;
import exiledsector.ui.refit.RefitShipDisplay;

import java.util.List;

public final class UnlockedWeapon extends UnlockedItem {

    private String baseWeaponId;
    private String weaponUid;

    UnlockedWeapon(String id, String definitionId, long seed, List<RolledModifier> explicitModifiers) {
        super(id, definitionId, seed, explicitModifiers);
    }

    UnlockedWeapon(Item source) {
        super(source);
        copyBinding(source);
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

    @Override
    public String baseId() {
        return baseWeaponId;
    }

    @Override
    public String uid() {
        return weaponUid;
    }

    @Override
    protected void bind(String boundBaseWeaponId, String boundWeaponUid) {
        baseWeaponId = boundBaseWeaponId;
        weaponUid = boundWeaponUid;
    }

    @Override
    public UnlockedWeaponFitting fitting() {
        return UnlockedWeaponFitting.INSTANCE;
    }

    @Override
    public UnlockedCatalogue catalogue() {
        return UnlockedWeapons.CATALOGUE;
    }

    @Override
    public String tooltipHeaderKey() {
        return "unlockedWeapon.tooltip.header";
    }

    @Override
    protected String rolledName() {
        WeaponSpecAPI baseSpec = UnlockedWeaponSpecs.baseSpec(baseWeaponId);
        return baseSpec == null ? null : UnlockedWeaponSpecs.modifiedName(baseSpec.getWeaponName());
    }

    @Override
    public ScaleContext scaleContext(HullSize hullSize) {
        WeaponSpecAPI baseSpec = UnlockedWeaponSpecs.baseSpec(baseWeaponId);
        return baseSpec == null ? super.scaleContext(hullSize) : ScaleContext.ofWeaponSize(baseSpec.getSize());
    }

    @Override
    protected ModifierEffects describedEffects() {
        WeaponSpecAPI weaponSpec = weaponUid == null ? null : UnlockedWeaponSpecs.spec(weaponUid);
        if (weaponSpec == null) {
            return modifierEffects();
        }
        ShipAPI refitShip = RefitShipDisplay.shownShip();
        return new WeaponLineEffects(modifierEffects(), weaponSpec, refitShip == null ? null : refitShip.getMutableStats());
    }

    @Override
    public String iconPath() {
        WeaponSpecAPI baseSpec = UnlockedWeaponSpecs.baseSpec(baseWeaponId);
        String spritePath = baseSpec == null ? null : baseSpec.getTurretSpriteName();
        return spritePath == null || spritePath.isEmpty() ? ItemDefinition.FALLBACK_ICON : spritePath;
    }
}
