package exiledsector.ui.refit;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.plugins.AutofitPlugin;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.UIPanelAPI;
import exiledsector.ExiledSector;
import exiledsector.PlayerFleet;
import exiledsector.compat.RefitFiltersCompat;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.unlocked.UnlockedItem;
import exiledsector.items.unlocked.UnlockedItemLoan;
import exiledsector.items.weapon.UnlockedWeapon;
import exiledsector.items.weapon.UnlockedWeaponFitting;
import exiledsector.items.weapon.UnlockedWeaponSpecs;

import java.awt.Color;
import java.util.List;
import java.util.Map;

import static exiledsector.ui.refit.UiReflection.call;

final class WeaponPickerKind implements PickerKind {

    static final WeaponPickerKind INSTANCE = new WeaponPickerKind();
    private static final String ROW_CONTENT_MARKER = "getInfo";
    private static final int UNIQUE_BASE_NAME_LABEL_INDEX = 1;

    private static final InjectionGuard GUARD = new InjectionGuard(WeaponPickerKind.class,
            "[ExiledSector] The weapon picker's DRM-unlocked list is off until the game restarts; mounted unlocked weapons keep working");

    private Class<?> pickerClass;

    private WeaponPickerKind() {
    }

    @Override
    public InjectionGuard guard() {
        return GUARD;
    }

    @Override
    public Class<?> pickerClass() throws ClassNotFoundException {
        if (pickerClass == null) {
            pickerClass = Class.forName(RefitFiltersCompat.PICKER_CLASS, false, WeaponPickerKind.class.getClassLoader());
        }
        return pickerClass;
    }

    @Override
    public String standardTabId() {
        return "exiledSector_weaponPickerStandard";
    }

    @Override
    public String unlockedTabId() {
        return "exiledSector_weaponPickerUnlocked";
    }

    @Override
    public String standardTabText() {
        return I18n.forGameText(() -> Translation.text("unlockedWeapon.refit.standard"));
    }

    @Override
    public String unlockedTabText(int fittingCount) {
        return I18n.forGameText(() -> Translation.msg("unlockedWeapon.refit.unlocked").arg("count", fittingCount).text());
    }

    @Override
    public boolean tabsOnLeft() {
        return true;
    }

    @Override
    public boolean familyOn() {
        return UnlockedWeaponSpecs.available() && ExiledSector.domainEnabledFor(ItemType.WEAPON);
    }

    @Override
    public int fittingCount(UIPanelAPI dialog) throws Throwable {
        WeaponSlotAPI slot = UiReflection.fieldOfType(dialog, WeaponSlotAPI.class);
        return slot == null ? 0 : UnlockedWeaponSpecs.countFitting(storedWeapons(), slot::weaponFits);
    }

    @Override
    public int lend(CargoAPI cargo) {
        return UnlockedItemLoan.lend(cargo, UnlockedWeaponFitting.INSTANCE, storedWeapons());
    }

    private static List<UnlockedWeapon> storedWeapons() {
        return UnlockedItemLoan.stored(ItemStore.get(), PlayerFleet.members(), UnlockedWeaponFitting.INSTANCE);
    }

    @Override
    public String specIdOf(Object row) throws Throwable {
        WeaponSpecAPI spec = specOf(row);
        return spec == null ? null : spec.getWeaponId();
    }

    @Override
    public boolean isUnlockedId(String specId) {
        return UnlockedWeaponSpecs.isUnlockedWeaponId(specId);
    }

    @Override
    public Map<String, UnlockedWeapon> ownedBySpecId() {
        return UnlockedItemLoan.bySpecId(ItemStore.get().owned(), UnlockedWeapon.class);
    }

    @Override
    public void dress(Object row, String specId, UnlockedItem item) throws Throwable {
        UIPanelAPI content = contentOf(row);
        WeaponSpecAPI spec = specOf(row);
        if (content == null || spec == null || !(item instanceof UnlockedWeapon weapon)) return;
        List<?> contentChildren = UiReflection.children(content);
        Color rarityColor = weapon.rarity().color();
        for (Object child : contentChildren) {
            if (child instanceof LabelAPI nameLabel && spec.getWeaponName().equals(nameLabel.getText())) {
                int alpha = nameLabel.getColor() == null ? 255 : nameLabel.getColor().getAlpha();
                nameLabel.setColor(new Color(rarityColor.getRed(), rarityColor.getGreen(), rarityColor.getBlue(), alpha));
                break;
            }
        }
        WeaponSpecAPI baseSpec = UnlockedWeaponSpecs.baseSpec(weapon.baseWeaponId());
        if (weapon.rarity() == ItemRarity.UNIQUE && baseSpec != null && contentChildren.size() > UNIQUE_BASE_NAME_LABEL_INDEX
                && contentChildren.get(UNIQUE_BASE_NAME_LABEL_INDEX) instanceof LabelAPI baseNameLabel) {
            baseNameLabel.setText(baseSpec.getWeaponName());
        }
    }

    private static UIPanelAPI contentOf(Object row) throws Throwable {
        for (Object value : UiReflection.fieldValuesWithMethod(call(row, "getRenderer"), ROW_CONTENT_MARKER, 0)) {
            if (value instanceof UIPanelAPI content) {
                return content;
            }
        }
        return null;
    }

    private static WeaponSpecAPI specOf(Object row) throws Throwable {
        UIPanelAPI content = contentOf(row);
        return content != null && call(content, ROW_CONTENT_MARKER) instanceof AutofitPlugin.AvailableWeapon available ? available.getSpec() : null;
    }
}
