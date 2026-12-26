package exiledsector.ui.refit;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.LabelAPI;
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
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.unlocked.spec.SpecFields;
import exiledsector.items.unlocked.UnlockedItem;
import exiledsector.items.weapon.UnlockedWeaponSpecs;

import java.awt.Color;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

final class UnlockedTooltipDressing implements TooltipDresser.Dressing {

    static final float SECTION_PAD = 10f;
    static final float HEADING_BACKGROUND_SCALE = 0.35f;
    static final String PREVIOUS_COMPONENT_FIELD = "prev";
    static final float SCROLL_STEP = 60f;

    private static final Map<Class<?>, Optional<UiReflection.DeclaredField>> SUBJECT_FIELDS = new HashMap<>();
    private static final Map<Class<?>, Optional<UiReflection.DeclaredField>> PREVIOUS_COMPONENT_FIELDS = new HashMap<>();

    private final TooltipMakerAPI tooltip;
    private final UnlockedItem item;
    private final Runnable vanillaBeforeShowing;
    private final VanillaTooltipBorder border;
    private final float footerHeight;
    private Object lastAddedComponent;
    private Object tintedLeftEdge;
    private float vanillaBottom;
    private float placedBottom = Float.NaN;
    private float scrollOffset;

    private UnlockedTooltipDressing(TooltipMakerAPI tooltip, UnlockedItem item, Runnable vanillaBeforeShowing, VanillaTooltipBorder border,
                                    float footerHeight) {
        this.tooltip = tooltip;
        this.item = item;
        this.vanillaBeforeShowing = vanillaBeforeShowing;
        this.border = border;
        this.footerHeight = footerHeight;
    }

    static UnlockedTooltipDressing attachTo(Object shownTooltip, Class<?> tooltipClass, VanillaTooltipBorder border) throws Throwable {
        if (!tooltipClass.isInstance(shownTooltip) || !(shownTooltip instanceof TooltipMakerAPI tooltipMaker)) return null;
        UnlockedItem item = subjectItem(shownTooltip);
        if (item == null) return null;
        Object beforeShowing = UiReflection.call(shownTooltip, "getBeforeShowing");
        UnlockedTooltipDressing dressing = new UnlockedTooltipDressing(tooltipMaker, item,
                beforeShowing instanceof Runnable vanilla ? vanilla : null, border,
                Boolean.TRUE.equals(UiReflection.call(shownTooltip, "isExpandable")) ? TooltipFit.EXPANDABLE_FOOTER_HEIGHT : 0f);
        dressing.keepDressed();
        return dressing;
    }

    @Override
    public Object tooltip() {
        return tooltip;
    }

    @Override
    public void keepShown(Object screenPanel) throws Throwable {
        keepDressed();
        PositionAPI screenPosition = ((UIComponentAPI) screenPanel).getPosition();
        keepOnScreen(Global.getSettings().getScreenHeight(), screenPosition.getX(), screenPosition.getY());
    }

    void keepDressed() throws Throwable {
        if (!sectionShown()) {
            dress();
        }
        if (border.leftEdge(tooltip) != tintedLeftEdge) {
            tintBorder();
        }
    }

    void keepOnScreen(float screenHeight, float parentLeft, float parentBottom) {
        PositionAPI tooltipPosition = tooltip.getPosition();
        float shownBottom = tooltipPosition.getY();
        if (shownBottom != placedBottom) {
            vanillaBottom = shownBottom;
        }
        float boxHeight = tooltipPosition.getHeight();
        scrollOffset = TooltipFit.clampScroll(scrollOffset, boxHeight, footerHeight, screenHeight);
        float fittedBottom = TooltipFit.bottom(vanillaBottom, boxHeight, footerHeight, screenHeight, scrollOffset);
        if (fittedBottom != shownBottom) {
            tooltipPosition.inBL(tooltipPosition.getX() - parentLeft, fittedBottom - parentBottom);
        }
        placedBottom = fittedBottom;
    }

    @Override
    public boolean scrollsOn(float screenHeight) {
        return TooltipFit.scrollRange(tooltip.getPosition().getHeight(), footerHeight, screenHeight) > 0f;
    }

    @Override
    public void scrollBy(float wheelNotches) {
        scrollOffset = Math.max(0f, scrollOffset - wheelNotches * SCROLL_STEP);
    }

    private void dress() throws Throwable {
        Optional<UiReflection.DeclaredField> previousField = previousComponentField(tooltip.getClass());
        Object vanillaPrevious = previousField.isPresent() ? SpecFields.read(tooltip, previousField.get()) : null;
        addSection();
        lastAddedComponent = previousField.isPresent() ? SpecFields.read(tooltip, previousField.get()) : tooltip.getPrev();
        styleUniqueTitle();
        if (previousField.isPresent()) {
            SpecFields.write(tooltip, previousField.get(), vanillaPrevious);
        }
        if (UiReflection.call(tooltip, "getContents") instanceof UIComponentAPI contents) {
            PositionAPI contentsPosition = contents.getPosition();
            contentsPosition.setSize(contentsPosition.getWidth(), tooltip.getHeightSoFar());
        }
        UiReflection.call(tooltip, "updateSize");
        if (vanillaBeforeShowing != null) {
            vanillaBeforeShowing.run();
        }
    }

    private boolean sectionShown() throws Throwable {
        if (lastAddedComponent == null) return false;
        for (Object child : UiReflection.children(UiReflection.call(tooltip, "getContents"))) {
            if (child == lastAddedComponent) return true;
        }
        return false;
    }

    private void addSection() {
        Color rarityColor = item.rarity().color();
        I18n.forGameText(() -> {
            String rarityName = item.rarity().displayName();
            String heading = Translation.msg(item.tooltipHeaderKey()).arg("rarity", rarityName).text();
            tooltip.addSectionHeading(heading, rarityColor, Misc.scaleColorOnly(rarityColor, HEADING_BACKGROUND_SCALE),
                    Alignment.MID, SECTION_PAD);
            ItemTooltip.addModifierLines(tooltip, item);
        });
    }

    private void styleUniqueTitle() throws Throwable {
        if (item.rarity() != ItemRarity.UNIQUE || !(UiReflection.call(tooltip, "getContents") instanceof UIComponentAPI contents)) return;
        String title = I18n.forGameText(item::name);
        for (Object child : UiReflection.children(contents)) {
            if (child instanceof LabelAPI titleLabel && titleLabel.getText() != null && titleLabel.getText().startsWith(title)) {
                titleLabel.setText(title);
                titleLabel.setColor(item.rarity().color());
                titleLabel.setAlignment(Alignment.MID);
                return;
            }
        }
    }

    private void tintBorder() throws Throwable {
        border.tint(tooltip, item.rarity().color());
        tintedLeftEdge = border.leftEdge(tooltip);
    }

    private static Optional<UiReflection.DeclaredField> previousComponentField(Class<?> tooltipType) throws Throwable {
        return firstFieldCached(PREVIOUS_COMPONENT_FIELDS, tooltipType, field -> PREVIOUS_COMPONENT_FIELD.equals(field.name()));
    }

    private static UnlockedItem subjectItem(Object shownTooltip) throws Throwable {
        Optional<UiReflection.DeclaredField> subjectField = firstFieldCached(SUBJECT_FIELDS, shownTooltip.getClass(),
                field -> WeaponSpecAPI.class.isAssignableFrom(field.type()) || FighterWingSpecAPI.class.isAssignableFrom(field.type()));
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

    private static Optional<UiReflection.DeclaredField> firstFieldCached(Map<Class<?>, Optional<UiReflection.DeclaredField>> cache, Class<?> type,
                                                                         Predicate<UiReflection.DeclaredField> matches) throws Throwable {
        Optional<UiReflection.DeclaredField> cachedField = cache.get(type);
        if (cachedField == null) {
            cachedField = UiReflection.instanceFields(type).stream().filter(matches).findFirst();
            cache.put(type, cachedField);
        }
        return cachedField;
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
