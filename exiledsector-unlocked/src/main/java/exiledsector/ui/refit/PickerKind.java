package exiledsector.ui.refit;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.UIPanelAPI;
import exiledsector.ExiledSector;
import exiledsector.PlayerFleet;
import exiledsector.items.ItemStore;
import exiledsector.items.unlocked.PrivateFitting;
import exiledsector.items.unlocked.UnlockedItem;
import exiledsector.items.unlocked.UnlockedItemLoan;

import java.awt.Color;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import static exiledsector.ui.refit.UiReflection.call;

abstract class PickerKind<R extends UnlockedItem> {

    static final String ROW_CONTENT_MARKER = "getInfo";

    private final PrivateFitting<R> fitting;
    private final String pickerClassName;
    private Class<?> pickerClass;

    PickerKind(PrivateFitting<R> fitting, String pickerClassName) {
        this.fitting = fitting;
        this.pickerClassName = pickerClassName;
    }

    public abstract InjectionGuard guard();

    public abstract String standardTabText();

    public abstract String unlockedTabText(int fittingCount);

    public abstract boolean tabsOnLeft();

    public abstract int fittingCount(UIPanelAPI dialog) throws Throwable;

    public abstract String specIdOf(Object row) throws Throwable;

    public abstract void dress(Object row, String specId, UnlockedItem item) throws Throwable;

    Class<?> pickerClass() throws ClassNotFoundException {
        if (pickerClass == null) {
            pickerClass = Class.forName(pickerClassName, false, PickerKind.class.getClassLoader());
        }
        return pickerClass;
    }

    boolean familyOn() {
        return fitting.family().available() && ExiledSector.domainEnabledFor(fitting.family().itemType());
    }

    int lend(CargoAPI cargo) {
        return UnlockedItemLoan.lend(cargo, fitting, storedItems());
    }

    List<R> storedItems() {
        return UnlockedItemLoan.stored(ItemStore.get(), PlayerFleet.members(), fitting);
    }

    boolean isUnlockedId(String specId) {
        return fitting.family().isPrivateId(specId);
    }

    Map<String, R> ownedBySpecId() {
        return UnlockedItemLoan.bySpecId(ItemStore.get().owned(), fitting.itemClass());
    }

    static UIPanelAPI rowContent(Object row) throws Throwable {
        for (Object value : UiReflection.fieldValuesWithMethod(call(row, "getRenderer"), ROW_CONTENT_MARKER, 0)) {
            if (value instanceof UIPanelAPI content) {
                return content;
            }
        }
        return null;
    }

    static void tintNameLabel(UIPanelAPI content, Predicate<String> isNameText, Color rarityColor) throws Throwable {
        for (Object child : UiReflection.children(content)) {
            if (child instanceof LabelAPI nameLabel && nameLabel.getText() != null && isNameText.test(nameLabel.getText())) {
                int alpha = nameLabel.getColor() == null ? 255 : nameLabel.getColor().getAlpha();
                nameLabel.setColor(new Color(rarityColor.getRed(), rarityColor.getGreen(), rarityColor.getBlue(), alpha));
                return;
            }
        }
    }
}
