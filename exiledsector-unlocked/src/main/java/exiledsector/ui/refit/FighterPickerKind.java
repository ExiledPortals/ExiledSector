package exiledsector.ui.refit;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.plugins.AutofitPlugin;
import com.fs.starfarer.api.ui.UIPanelAPI;
import exiledsector.ExiledSector;
import exiledsector.PlayerFleet;
import exiledsector.compat.RefitFiltersCompat;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;
import exiledsector.items.lpc.UnlockedLpc;
import exiledsector.items.lpc.UnlockedLpcFitting;
import exiledsector.items.lpc.UnlockedLpcSpecs;
import exiledsector.items.unlocked.UnlockedItem;
import exiledsector.items.unlocked.UnlockedItemLoan;

import java.util.List;
import java.util.Map;

import static exiledsector.ui.refit.UiReflection.call;

final class FighterPickerKind implements PickerKind {

    static final FighterPickerKind INSTANCE = new FighterPickerKind();

    private static final InjectionGuard GUARD = new InjectionGuard(FighterPickerKind.class,
            "[ExiledSector] The fighter picker's DRM-unlocked list is off until the game restarts; fitted unlocked LPCs keep working");

    private Class<?> pickerClass;

    private FighterPickerKind() {
    }

    @Override
    public InjectionGuard guard() {
        return GUARD;
    }

    @Override
    public Class<?> pickerClass() throws ClassNotFoundException {
        if (pickerClass == null) {
            pickerClass = Class.forName(RefitFiltersCompat.FIGHTER_PICKER_CLASS, false, FighterPickerKind.class.getClassLoader());
        }
        return pickerClass;
    }

    @Override
    public String standardTabId() {
        return "exiledSector_fighterPickerStandard";
    }

    @Override
    public String unlockedTabId() {
        return "exiledSector_fighterPickerUnlocked";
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
    public boolean familyOn() {
        return UnlockedLpcSpecs.available() && ExiledSector.domainEnabledFor(ItemType.LPC);
    }

    @Override
    public int fittingCount(UIPanelAPI dialog) {
        return storedLpcs().size();
    }

    @Override
    public int lend(CargoAPI cargo) {
        return UnlockedItemLoan.lend(cargo, UnlockedLpcFitting.INSTANCE, storedLpcs());
    }

    private static List<UnlockedLpc> storedLpcs() {
        return UnlockedItemLoan.stored(ItemStore.get(), PlayerFleet.members(), UnlockedLpcFitting.INSTANCE);
    }

    @Override
    public String specIdOf(Object row) throws Throwable {
        FighterWingSpecAPI spec = call(row, "getCustomData") instanceof AutofitPlugin.AvailableFighter available ? available.getWingSpec() : null;
        return spec == null ? null : spec.getId();
    }

    @Override
    public boolean isUnlockedId(String specId) {
        return UnlockedLpcSpecs.isUnlockedLpcId(specId);
    }

    @Override
    public Map<String, UnlockedLpc> ownedBySpecId() {
        return UnlockedItemLoan.bySpecId(ItemStore.get().owned(), UnlockedLpc.class);
    }

    @Override
    public void dress(Object row, String specId, UnlockedItem item) {
    }
}
