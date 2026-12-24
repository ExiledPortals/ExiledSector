package exiledsector.ui.refit;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.plugins.AutofitPlugin;
import com.fs.starfarer.api.ui.UIPanelAPI;
import exiledsector.ExiledSector;
import exiledsector.compat.RefitFiltersCompat;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.items.lpc.UnlockedLpc;
import exiledsector.items.lpc.UnlockedLpcFitting;
import exiledsector.items.unlocked.UnlockedItem;

import static exiledsector.ui.refit.UiReflection.call;

final class FighterPickerKind extends PickerKind<UnlockedLpc> {

    static final FighterPickerKind INSTANCE = new FighterPickerKind();

    private static final InjectionGuard GUARD = new InjectionGuard(FighterPickerKind.class,
            ExiledSector.LOG_PREFIX + "The fighter picker's DRM-unlocked list is off until the game restarts; fitted unlocked LPCs keep working");

    private FighterPickerKind() {
        super(UnlockedLpcFitting.INSTANCE, RefitFiltersCompat.FIGHTER_PICKER_CLASS);
    }

    @Override
    public InjectionGuard guard() {
        return GUARD;
    }

    @Override
    public String standardTabText() {
        return I18n.forGameText(() -> Translation.text("unlockedLpc.refit.standard"));
    }

    @Override
    public String unlockedTabText(int fittingCount) {
        return I18n.forGameText(() -> Translation.msg("unlockedLpc.refit.unlocked").arg("count", fittingCount).text());
    }

    @Override
    public boolean tabsOnLeft() {
        return false;
    }

    @Override
    public int fittingCount(UIPanelAPI dialog) {
        return storedItems().size();
    }

    @Override
    public String specIdOf(Object row) throws Throwable {
        FighterWingSpecAPI spec = specOf(row);
        return spec == null ? null : spec.getId();
    }

    @Override
    public void dress(Object row, String specId, UnlockedItem item) throws Throwable {
        FighterWingSpecAPI spec = specOf(row);
        ShipVariantAPI fighter = spec == null ? null : spec.getVariant();
        UIPanelAPI content = rowContent(row);
        if (content == null || fighter == null || fighter.getHullSpec() == null) return;
        String fighterName = fighter.getHullSpec().getHullName();
        tintNameLabel(content, labelText -> labelText.startsWith(fighterName), item.rarity().color());
    }

    private static FighterWingSpecAPI specOf(Object row) throws Throwable {
        return call(row, "getCustomData") instanceof AutofitPlugin.AvailableFighter available ? available.getWingSpec() : null;
    }
}
