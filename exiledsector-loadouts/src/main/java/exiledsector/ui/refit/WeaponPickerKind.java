package exiledsector.ui.refit;

import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.plugins.AutofitPlugin;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.UIPanelAPI;
import exiledsector.ExiledSector;
import exiledsector.compat.RefitFiltersCompat;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.unlocked.UnlockedItem;
import exiledsector.items.weapon.UnlockedWeapon;
import exiledsector.items.weapon.UnlockedWeaponFitting;
import exiledsector.items.weapon.UnlockedWeaponSpecs;

import java.util.List;

import static exiledsector.ui.refit.UiReflection.call;

final class WeaponPickerKind extends PickerKind<UnlockedWeapon> {

    static final WeaponPickerKind INSTANCE = new WeaponPickerKind();
    private static final int UNIQUE_BASE_NAME_LABEL_INDEX = 1;

    private static final InjectionGuard GUARD = new InjectionGuard(WeaponPickerKind.class,
            ExiledSector.LOG_PREFIX + "The weapon picker's DRM-unlocked list is off until the game restarts; mounted unlocked weapons keep working");

    private WeaponPickerKind() {
        super(UnlockedWeaponFitting.INSTANCE, RefitFiltersCompat.PICKER_CLASS);
    }

    @Override
    public InjectionGuard guard() {
        return GUARD;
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
    public int fittingCount(UIPanelAPI dialog) throws Throwable {
        WeaponSlotAPI slot = UiReflection.fieldOfType(dialog, WeaponSlotAPI.class);
        return slot == null ? 0 : UnlockedWeaponSpecs.countFitting(storedItems(), slot::weaponFits);
    }

    @Override
    public String specIdOf(Object row) throws Throwable {
        WeaponSpecAPI spec = specOf(row);
        return spec == null ? null : spec.getWeaponId();
    }

    @Override
    public void dress(Object row, String specId, UnlockedItem item) throws Throwable {
        UIPanelAPI content = rowContent(row);
        WeaponSpecAPI spec = specOf(row);
        if (content == null || spec == null || !(item instanceof UnlockedWeapon weapon)) return;
        tintNameLabel(content, spec.getWeaponName()::equals, weapon.rarity().color());
        List<?> contentChildren = UiReflection.children(content);
        WeaponSpecAPI baseSpec = UnlockedWeaponSpecs.baseSpec(weapon.baseWeaponId());
        if (weapon.rarity() == ItemRarity.UNIQUE && baseSpec != null && contentChildren.size() > UNIQUE_BASE_NAME_LABEL_INDEX
                && contentChildren.get(UNIQUE_BASE_NAME_LABEL_INDEX) instanceof LabelAPI baseNameLabel) {
            baseNameLabel.setText(baseSpec.getWeaponName());
        }
    }

    private static WeaponSpecAPI specOf(Object row) throws Throwable {
        UIPanelAPI content = rowContent(row);
        return content != null && call(content, ROW_CONTENT_MARKER) instanceof AutofitPlugin.AvailableWeapon available ? available.getSpec() : null;
    }
}
