package exiledsector.ui.refit;

import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.ExiledSector;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemTooltip;
import exiledsector.items.lpc.UnlockedLpcSpecs;
import exiledsector.items.unlocked.SpecFields;
import exiledsector.items.unlocked.UnlockedItem;
import exiledsector.items.weapon.UnlockedWeaponSpecs;

import java.awt.Color;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

final class UnlockedTooltipDressing implements Runnable {

    static final float SECTION_PAD = 10f;
    static final float HEADING_BACKGROUND_SCALE = 0.35f;

    private static final Map<Class<?>, Optional<UiReflection.DeclaredField>> SUBJECT_FIELDS = new HashMap<>();

    private final Object tooltip;
    private final UnlockedItem item;
    private final Runnable vanillaBeforeShowing;
    private final VanillaTooltipBorder border;
    private Object tintedLeftEdge;

    private UnlockedTooltipDressing(Object tooltip, UnlockedItem item, Runnable vanillaBeforeShowing, VanillaTooltipBorder border) {
        this.tooltip = tooltip;
        this.item = item;
        this.vanillaBeforeShowing = vanillaBeforeShowing;
        this.border = border;
    }

    static UnlockedTooltipDressing attachTo(Object shownTooltip, Class<?> tooltipClass, VanillaTooltipBorder border) throws Throwable {
        if (!tooltipClass.isInstance(shownTooltip) || !(shownTooltip instanceof TooltipMakerAPI)) return null;
        Object beforeShowing = UiReflection.call(shownTooltip, "getBeforeShowing");
        if (beforeShowing instanceof UnlockedTooltipDressing dressing) return dressing;
        UnlockedItem item = subjectItem(shownTooltip);
        if (item == null) return null;
        UnlockedTooltipDressing dressing = new UnlockedTooltipDressing(shownTooltip, item,
                beforeShowing instanceof Runnable vanilla ? vanilla : null, border);
        UiReflection.call(shownTooltip, "setBeforeShowing", dressing);
        dressing.showAgain();
        return dressing;
    }

    // java:S1181: the tooltip is a vanilla panel reached by reflection; a failure leaves it as vanilla drew it
    @SuppressWarnings("java:S1181")
    @Override
    public void run() {
        try {
            dress();
        } catch (Throwable e) {
            UnlockedTooltipWatcher.GUARD.disable(e);
        }
        if (vanillaBeforeShowing != null) {
            vanillaBeforeShowing.run();
        }
    }

    void keepBorder() throws Throwable {
        if (border.leftEdge(tooltip) != tintedLeftEdge) {
            tintBorder();
        }
    }

    private void showAgain() throws Throwable {
        Object widget = UiReflection.call(tooltip, "getWidgetAttachedTo");
        if (widget != null && UiReflection.hasMethod(widget, "showTooltip", 1)) {
            UiReflection.call(widget, "showTooltip", (Object) null);
        } else {
            dress();
        }
    }

    private void dress() throws Throwable {
        addSection((TooltipMakerAPI) tooltip);
        if (UiReflection.call(tooltip, "getContents") instanceof UIComponentAPI contents) {
            PositionAPI contentsPosition = contents.getPosition();
            contentsPosition.setSize(contentsPosition.getWidth(), ((TooltipMakerAPI) tooltip).getHeightSoFar());
        }
        UiReflection.call(tooltip, "updateSize");
        tintBorder();
    }

    private void addSection(TooltipMakerAPI tooltipMaker) {
        Color rarityColor = item.rarity().color();
        I18n.forGameText(() -> {
            String rarityName = Translation.text("ui.socketStorage.rarity." + item.rarity().name().toLowerCase(Locale.ROOT));
            String heading = Translation.msg(item.tooltipHeaderKey()).arg("rarity", rarityName).text();
            tooltipMaker.addSectionHeading(heading, rarityColor, Misc.scaleColorOnly(rarityColor, HEADING_BACKGROUND_SCALE),
                    Alignment.MID, SECTION_PAD);
            ItemTooltip.addModifierLines(tooltipMaker, item);
        });
    }

    private void tintBorder() throws Throwable {
        border.tint(tooltip, item.rarity().color());
        tintedLeftEdge = border.leftEdge(tooltip);
    }

    private static UnlockedItem subjectItem(Object shownTooltip) throws Throwable {
        Optional<UiReflection.DeclaredField> subjectField = SUBJECT_FIELDS.get(shownTooltip.getClass());
        if (subjectField == null) {
            subjectField = UiReflection.instanceFields(shownTooltip.getClass()).stream()
                    .filter(field -> field.owner() == shownTooltip.getClass())
                    .filter(field -> WeaponSpecAPI.class.isAssignableFrom(field.type()) || FighterWingSpecAPI.class.isAssignableFrom(field.type()))
                    .findFirst();
            SUBJECT_FIELDS.put(shownTooltip.getClass(), subjectField);
        }
        if (subjectField.isEmpty()) return null;
        Object subject = SpecFields.read(shownTooltip, subjectField.get());
        String specId = null;
        if (subject instanceof WeaponSpecAPI weapon && UnlockedWeaponSpecs.isUnlockedWeaponId(weapon.getWeaponId())) {
            specId = weapon.getWeaponId();
        } else if (subject instanceof FighterWingSpecAPI wing && UnlockedLpcSpecs.isUnlockedLpcId(wing.getId())) {
            specId = wing.getId();
        }
        return specId == null ? null : ownedItem(specId);
    }

    private static UnlockedItem ownedItem(String specId) {
        ItemStore store = ItemStore.get();
        if (store == null) return null;
        for (Item owned : store.owned()) {
            if (owned instanceof UnlockedItem unlocked && specId.equals(unlocked.specId()) && ExiledSector.domainEnabledFor(unlocked.type())) {
                return unlocked;
            }
        }
        return null;
    }
}
