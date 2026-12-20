package exiledsector.ui.refit;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.ui.UIPanelAPI;
import exiledsector.items.unlocked.UnlockedItem;

import java.util.List;
import java.util.Map;

interface PickerKind {

    List<PickerKind> ALL = List.of(WeaponPickerKind.INSTANCE, FighterPickerKind.INSTANCE);

    Class<?> pickerClass() throws ClassNotFoundException;

    InjectionGuard guard();

    String standardTabId();

    String unlockedTabId();

    String standardTabText();

    String unlockedTabText(int fittingCount);

    boolean tabsOnLeft();

    boolean familyOn();

    int fittingCount(UIPanelAPI dialog) throws Throwable;

    int lend(CargoAPI cargo);

    String specIdOf(Object row) throws Throwable;

    boolean isUnlockedId(String specId);

    Map<String, ? extends UnlockedItem> ownedBySpecId();

    void dress(Object row, String specId, UnlockedItem item) throws Throwable;
}
