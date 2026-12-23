package exiledsector.ui.refit.filter;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.ButtonAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.Fonts;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.TextFieldAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.ModSounds;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.skills.skilleffect.render.SpriteCache;
import exiledsector.ui.UiFonts;
import exiledsector.ui.socket.GameTextTooltip;
import exiledsector.ui.util.GlScope;
import exiledsector.ui.util.TextLabel;
import org.lazywizard.lazylib.ui.LazyFont;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

final class FilterPanel extends BaseCustomUIPanelPlugin {

    static final String LABEL_FONT = Fonts.ORBITRON_12;
    static final float ROW_HEIGHT = 25f;
    static final float TOP_GAP = 5f;
    static final float ROW_GAP = 5f;
    static final float BOTTOM_GAP = 6f;
    static final float BUTTON_GAP = 1f;
    static final int COLUMNS = 3;
    static final float SORT_LABEL_WIDTH = 42f;
    static final float SORT_LABEL_TOP = 7f;
    static final float ICON_SIZE = 20f;
    static final float HIDDEN_ICON_ALPHA = 0.3f;
    static final float SORT_ARROW_HALF_WIDTH = 3f;
    static final float SORT_ARROW_HEIGHT = 4f;
    static final float SORT_ARROW_RIGHT_PAD = 6f;
    static final float SEARCH_HINT_LEFT = 6f;
    static final float SEARCH_HINT_TOP = 6f;
    static final float TOOLTIP_WIDTH = 320f;
    static final float SEARCH_SETTLE_SECONDS = 0.25f;
    static final int SEARCH_MAX_CHARS = 40;
    static final String CLICK_SOUND = "ui_button_pressed";
    private static final SpriteCache ICONS = new SpriteCache(FilterPanel.class);

    private enum Action {RESET, NEXT_STAT}

    private record DamageToggle(DamageFilter filter) {
    }

    private record TraitToggle(WeaponTrait trait, boolean withTraitSide) {
    }

    private record SortChoice(SortKey key) {
    }

    private final FilterState state;
    private final float panelWidth;
    private final Map<DamageFilter, ButtonAPI> damageToggles = new EnumMap<>(DamageFilter.class);
    private final TextLabel searchHint = new TextLabel(UiFonts.HINT, Misc.getGrayColor(), LazyFont.TextAnchor.TOP_LEFT);
    private final TextLabel sortLabel = new TextLabel(UiFonts.HINT, Misc.getGrayColor(), LazyFont.TextAnchor.TOP_LEFT);
    private CustomPanelAPI panel;
    private PositionAPI panelPosition;
    private TextFieldAPI searchField;
    private float searchTop;
    private float sortTop;
    private StatSlider slider;
    private ButtonAPI activeSortButton;
    private String typedSearch;
    private float searchSettleSeconds;

    private FilterPanel(FilterState state, float panelWidth) {
        this.state = state;
        this.panelWidth = panelWidth;
        this.typedSearch = state.searchText();
    }

    static FilterPanel create(FilterState state, float panelWidth, boolean focusSearch) {
        FilterPanel filterPanel = new FilterPanel(state, panelWidth);
        I18n.forGameText(() -> filterPanel.build(focusSearch));
        return filterPanel;
    }

    static float heightFor(PickerType pickerType) {
        int rows = pickerType.traits().isEmpty() ? 3 : 4;
        return TOP_GAP + rows * ROW_HEIGHT + (rows - 1) * ROW_GAP + BOTTOM_GAP;
    }

    CustomPanelAPI panel() {
        return panel;
    }

    void commitSearch() {
        if (searchSettleSeconds > 0f) {
            searchSettleSeconds = 0f;
            state.search(typedSearch);
        }
    }

    boolean searchFocused() {
        return searchField != null && searchField.hasFocus();
    }

    private void build(boolean focusSearch) {
        PickerType pickerType = state.pickerType();
        panel = Global.getSettings().createCustom(panelWidth, heightFor(pickerType), this);
        TooltipMakerAPI controls = panel.createUIElement(panelWidth, heightFor(pickerType), false);
        controls.setAreaCheckboxFont(LABEL_FONT);
        float rowTop = TOP_GAP;
        addSearchRow(controls, rowTop, focusSearch);
        rowTop += ROW_HEIGHT + ROW_GAP;
        if (!pickerType.traits().isEmpty()) {
            addTraitRow(controls, rowTop, pickerType.traits());
            rowTop += ROW_HEIGHT + ROW_GAP;
        }
        addDamageRow(controls, rowTop);
        rowTop += ROW_HEIGHT + ROW_GAP;
        addSortRow(controls, rowTop, pickerType.sortKeys());
        panel.addUIElement(controls).inTL(0f, 0f);
    }

    private void addSearchRow(TooltipMakerAPI controls, float rowTop, boolean focusSearch) {
        ButtonAPI reset = checkbox(controls, Translation.text("pickerFilters.reset"), Action.RESET, halfColumnWidth(), ROW_HEIGHT, false);
        reset.getPosition().inTL(0f, rowTop);
        tooltip(controls, reset, Translation.text("pickerFilters.resetTooltip"));
        float fieldLeft = halfColumnWidth() + BUTTON_GAP;
        searchField = controls.addTextField(panelWidth - fieldLeft, ROW_HEIGHT, Fonts.DEFAULT_SMALL, 0f);
        searchField.getPosition().inTL(fieldLeft, rowTop);
        searchField.setMaxChars(SEARCH_MAX_CHARS);
        searchField.setText(state.searchText());
        if (focusSearch) {
            searchField.grabFocus();
        }
        searchTop = rowTop;
        searchHint.set(Translation.text("pickerFilters.searchHint"));
    }

    private void addTraitRow(TooltipMakerAPI controls, float rowTop, List<WeaponTrait> traits) {
        float groupWidth = (panelWidth - BUTTON_GAP * (traits.size() - 1)) / traits.size();
        float groupLeft = 0f;
        for (WeaponTrait trait : traits) {
            TraitChoice choice = state.choice(trait);
            String withText = Translation.text(trait.messageKey(true));
            String withoutText = Translation.text(trait.messageKey(false));
            float withWidth = splitByText(groupWidth, withText, withoutText);
            for (boolean withTraitSide : new boolean[]{true, false}) {
                float toggleWidth = withTraitSide ? withWidth : groupWidth - BUTTON_GAP - withWidth;
                ButtonAPI toggle = checkbox(controls, withTraitSide ? withText : withoutText, new TraitToggle(trait, withTraitSide),
                        toggleWidth, ROW_HEIGHT, choice.shows(withTraitSide));
                toggle.getPosition().inTL(groupLeft + (withTraitSide ? 0f : withWidth + BUTTON_GAP), rowTop);
                tooltip(controls, toggle, Translation.text(trait.tooltipKey(withTraitSide)));
            }
            groupLeft += groupWidth + BUTTON_GAP;
        }
    }

    private void addDamageRow(TooltipMakerAPI controls, float rowTop) {
        DamageFilter[] filters = DamageFilter.values();
        float togglesWidth = columnWidth() + BUTTON_GAP + halfColumnWidth();
        float toggleWidth = (togglesWidth - BUTTON_GAP * (filters.length - 1)) / filters.length;
        float toggleLeft = 0f;
        for (DamageFilter filter : filters) {
            boolean iconShown = filter.iconPath() != null && ICONS.ensureLoaded(filter.iconPath());
            String text = iconShown ? "" : Translation.text(filter.messageKey());
            ButtonAPI toggle = checkbox(controls, text, new DamageToggle(filter), toggleWidth, ROW_HEIGHT, state.shows(filter));
            toggle.getPosition().inTL(toggleLeft, rowTop);
            tooltip(controls, toggle, Translation.text(filter.messageKey() + "Tooltip"));
            if (iconShown) {
                damageToggles.put(filter, toggle);
            }
            toggleLeft += toggleWidth + BUTTON_GAP;
        }
        float statLeft = toggleLeft;
        FilterStat shownStat = state.sliderStat();
        ButtonAPI statButton = checkbox(controls, Translation.text(shownStat.labelKey()), Action.NEXT_STAT, halfColumnWidth(), ROW_HEIGHT,
                state.limits(shownStat));
        statButton.getPosition().inTL(statLeft, rowTop);
        tooltip(controls, statButton, Translation.text(shownStat.tooltipKey()));
        float sliderLeft = statLeft + halfColumnWidth() + BUTTON_GAP;
        slider = new StatSlider(state, sliderLeft, rowTop, panelWidth - sliderLeft, ROW_HEIGHT);
    }

    private void addSortRow(TooltipMakerAPI controls, float rowTop, List<SortKey> sortKeys) {
        sortTop = rowTop;
        sortLabel.set(Translation.text("pickerFilters.sortBy"));
        float keyWidth = (panelWidth - SORT_LABEL_WIDTH - BUTTON_GAP * (sortKeys.size() - 1)) / sortKeys.size();
        float keyLeft = SORT_LABEL_WIDTH;
        for (SortKey key : sortKeys) {
            boolean active = state.sortKey() == key;
            ButtonAPI keyButton = checkbox(controls, Translation.text(key.labelKey()), new SortChoice(key), keyWidth, ROW_HEIGHT, active);
            keyButton.getPosition().inTL(keyLeft, rowTop);
            tooltip(controls, keyButton, Translation.text(key.tooltipKey()));
            if (active) {
                activeSortButton = keyButton;
            }
            keyLeft += keyWidth + BUTTON_GAP;
        }
    }

    private static float splitByText(float groupWidth, String firstText, String secondText) {
        float firstTextWidth = Global.getSettings().computeStringWidth(firstText, LABEL_FONT);
        float secondTextWidth = Global.getSettings().computeStringWidth(secondText, LABEL_FONT);
        float sharedPadding = (groupWidth - BUTTON_GAP - firstTextWidth - secondTextWidth) / 2f;
        return sharedPadding > 0f ? firstTextWidth + sharedPadding : (groupWidth - BUTTON_GAP) / 2f;
    }

    private float columnWidth() {
        return (panelWidth - BUTTON_GAP * (COLUMNS - 1)) / COLUMNS;
    }

    private float halfColumnWidth() {
        return (columnWidth() - BUTTON_GAP) / 2f;
    }

    private static ButtonAPI checkbox(TooltipMakerAPI controls, String text, Object buttonData, float buttonWidth, float buttonHeight,
                                      boolean checked) {
        ButtonAPI button = controls.addAreaCheckbox(text, buttonData, Misc.getBasePlayerColor(), Misc.getDarkPlayerColor(),
                Misc.getBrightPlayerColor(), buttonWidth, buttonHeight, 0f);
        button.setChecked(checked);
        return button;
    }

    private static void tooltip(TooltipMakerAPI controls, UIComponentAPI component, String text) {
        controls.addTooltipTo(GameTextTooltip.plain(TOOLTIP_WIDTH, text), component, TooltipMakerAPI.TooltipLocation.ABOVE);
    }

    @Override
    public void positionChanged(PositionAPI position) {
        panelPosition = position;
    }

    @Override
    public void buttonPressed(Object buttonId) {
        if (PickerFilters.GUARD.failed()) {
            return;
        }
        try {
            pressButton(buttonId);
        } catch (RuntimeException | LinkageError e) {
            PickerFilters.GUARD.disable(e);
        }
    }

    private void pressButton(Object buttonId) {
        ModSounds.playUi(CLICK_SOUND);
        if (buttonId == Action.RESET) {
            searchSettleSeconds = 0f;
            state.reset();
        } else if (buttonId == Action.NEXT_STAT) {
            state.showNextSliderStat();
        } else if (buttonId instanceof DamageToggle toggle) {
            state.toggle(toggle.filter());
        } else if (buttonId instanceof TraitToggle toggle) {
            state.click(toggle.trait(), toggle.withTraitSide());
        } else if (buttonId instanceof SortChoice choice) {
            state.sortBy(choice.key());
        }
    }

    @Override
    public void advance(float amount) {
        if (PickerFilters.GUARD.failed()) {
            return;
        }
        try {
            settleSearch(amount);
        } catch (RuntimeException | LinkageError e) {
            PickerFilters.GUARD.disable(e);
        }
    }

    private void settleSearch(float amount) {
        if (searchField == null) {
            return;
        }
        String fieldText = searchField.getText();
        if (!fieldText.equals(typedSearch)) {
            typedSearch = fieldText;
            searchSettleSeconds = SEARCH_SETTLE_SECONDS;
        } else if (searchSettleSeconds > 0f) {
            searchSettleSeconds -= amount;
            if (searchSettleSeconds <= 0f) {
                state.search(typedSearch);
            }
        }
    }

    @Override
    public void processInput(List<InputEventAPI> events) {
        if (PickerFilters.GUARD.failed()) {
            return;
        }
        try {
            handleInput(events);
        } catch (RuntimeException | LinkageError e) {
            PickerFilters.GUARD.disable(e);
        }
    }

    private void handleInput(List<InputEventAPI> events) {
        if (panelPosition == null || slider == null) {
            return;
        }
        float panelLeft = panelPosition.getX();
        float panelTop = panelPosition.getY() + panelPosition.getHeight();
        for (InputEventAPI event : events) {
            if (!event.isConsumed() || slider.dragging()) {
                slider.processInput(event, panelLeft, panelTop);
            }
        }
    }

    @Override
    public void render(float alphaMult) {
        if (PickerFilters.GUARD.failed()) {
            return;
        }
        try {
            renderPanel(alphaMult);
        } catch (RuntimeException | LinkageError e) {
            PickerFilters.GUARD.disable(e);
        }
    }

    private void renderPanel(float alphaMult) {
        if (panelPosition == null) {
            return;
        }
        float panelLeft = panelPosition.getX();
        float panelTop = panelPosition.getY() + panelPosition.getHeight();
        renderDamageIcons(alphaMult);
        if (activeSortButton != null) {
            renderSortArrow(activeSortButton.getPosition(), alphaMult);
        }
        if (searchField != null && typedSearch.isEmpty() && !searchField.hasFocus()) {
            searchHint.setAlpha(alphaMult);
            searchHint.draw(searchField.getPosition().getX() + SEARCH_HINT_LEFT, panelTop - searchTop - SEARCH_HINT_TOP);
        }
        sortLabel.setAlpha(alphaMult);
        sortLabel.draw(panelLeft, panelTop - sortTop - SORT_LABEL_TOP);
        if (slider != null) {
            slider.render(panelLeft, panelTop, alphaMult);
        }
    }

    private void renderDamageIcons(float alphaMult) {
        for (Map.Entry<DamageFilter, ButtonAPI> toggle : damageToggles.entrySet()) {
            SpriteAPI icon = ICONS.sprite(toggle.getKey().iconPath());
            PositionAPI togglePosition = toggle.getValue().getPosition();
            icon.setSize(ICON_SIZE, ICON_SIZE);
            icon.setAlphaMult(alphaMult * (state.shows(toggle.getKey()) ? 1f : HIDDEN_ICON_ALPHA));
            icon.renderAtCenter(togglePosition.getCenterX(), togglePosition.getCenterY());
        }
    }

    private void renderSortArrow(PositionAPI buttonPosition, float alphaMult) {
        float centreX = buttonPosition.getX() + buttonPosition.getWidth() - SORT_ARROW_RIGHT_PAD;
        float centreY = buttonPosition.getCenterY();
        float tipOffset = state.sortDescending() ? -SORT_ARROW_HEIGHT / 2f : SORT_ARROW_HEIGHT / 2f;
        Color arrowColor = Misc.getBrightPlayerColor();
        try (GlScope scope = GlScope.flat()) {
            GL11.glColor4f(arrowColor.getRed() / 255f, arrowColor.getGreen() / 255f, arrowColor.getBlue() / 255f, alphaMult);
            GL11.glBegin(GL11.GL_TRIANGLES);
            GL11.glVertex2f(centreX - SORT_ARROW_HALF_WIDTH, centreY - tipOffset);
            GL11.glVertex2f(centreX + SORT_ARROW_HALF_WIDTH, centreY - tipOffset);
            GL11.glVertex2f(centreX, centreY + tipOffset);
            GL11.glEnd();
        }
    }

    void dispose() {
        searchHint.dispose();
        sortLabel.dispose();
        if (slider != null) {
            slider.dispose();
        }
    }
}
