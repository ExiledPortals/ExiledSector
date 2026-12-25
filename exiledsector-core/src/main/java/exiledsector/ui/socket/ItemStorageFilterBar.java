package exiledsector.ui.socket;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.ButtonAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.CutStyle;
import com.fs.starfarer.api.ui.Fonts;
import com.fs.starfarer.api.ui.TextFieldAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.ui.VanillaText;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class ItemStorageFilterBar {

    static final float FIELD_HEIGHT = 26f;
    private static final float MIN_MENU_BUTTON_WIDTH = 150f;
    private static final int NARROW_MENU_COLUMNS = 2;
    private static final float LABEL_WIDTH = 70f;
    private static final float SEARCH_TOOLTIP_WIDTH = 360f;
    private static final float BUTTON_TEXT_PADDING = 30f;
    private static final float SEARCH_DELAY_SECONDS = 0.25f;

    private enum Control {RESET_FILTERS, ADVANCED_SEARCH}

    private enum Menu {STATUS, RARITY, TYPE, SORT}

    private record MenuButton(Menu menu) {
    }

    private record StatusChip(ItemStorageFilter.Status status) {
    }

    private record RarityChip(ItemRarity rarity) {
    }

    private record SortChip(ItemStorageFilter.Sort sort) {
    }

    private final ItemStoragePanel storage;
    private final ItemStorageFilter storageFilter;
    private final FilterMenu filterMenu;
    private final Map<Menu, ButtonAPI> menuButtons = new EnumMap<>(Menu.class);
    private final Map<Menu, FilterMenu.Anchor> vanillaTabAnchors = new EnumMap<>(Menu.class);
    private UIComponentAPI searchRowElement;
    private UIComponentAPI controlsElement;
    private ButtonAPI resetFiltersButton;
    private ButtonAPI advancedSearchButton;
    private TextFieldAPI searchField;
    private String typedQuery;
    private float searchDelay;

    ItemStorageFilterBar(ItemStoragePanel storage, ItemStorageFilter storageFilter) {
        this.storage = storage;
        this.storageFilter = storageFilter;
        this.filterMenu = new FilterMenu(storage::buttonPressed, () -> storage.queue(this::closeMenu));
    }

    UIComponentAPI searchRowElement() {
        return searchRowElement;
    }

    UIComponentAPI controlsElement() {
        return controlsElement;
    }

    UIComponentAPI menuPanel() {
        return filterMenu.panel();
    }

    boolean menuOpen() {
        return filterMenu.isOpen();
    }

    void raiseMenu() {
        filterMenu.raise();
    }

    boolean isTyping() {
        return searchField != null && searchField.hasFocus();
    }

    boolean buttonPressed(Object id) {
        if (id == Control.RESET_FILTERS) {
            resetFilters();
        } else if (id == Control.ADVANCED_SEARCH) {
            storage.toggleAdvancedSearch();
        } else if (id instanceof MenuButton button) {
            menuButtonPressed(button.menu());
        } else if (id instanceof StatusChip chip) {
            storageFilter.toggleStatus(chip.status());
            filtersChanged();
        } else if (id instanceof RarityChip chip) {
            storageFilter.toggleRarity(chip.rarity());
            filtersChanged();
            storage.refreshAdvancedSearch();
        } else if (id instanceof SortChip chip) {
            storageFilter.setSort(chip.sort());
            closeMenu();
            storage.rebuildControls();
        } else if (id instanceof TypeChip chip) {
            chip.type().toggleIn(storageFilter);
            storage.reloadRows();
            filtersChanged();
            storage.refreshAdvancedSearch();
        } else {
            return false;
        }
        return true;
    }

    void advanceSearch(float amount) {
        if (searchField == null || storage.isConfirmOpen()) {
            return;
        }
        String searchText = searchField.getText();
        if (!searchText.equals(typedQuery)) {
            typedQuery = searchText;
            searchDelay = SEARCH_DELAY_SECONDS;
        } else if (searchDelay > 0f) {
            searchDelay -= amount;
            if (searchDelay <= 0f) {
                storageFilter.setQuery(typedQuery);
                I18n.forGameText(storage::rebuildGrid);
            }
        }
    }

    private void menuButtonPressed(Menu menu) {
        if (filterMenu.isOpen(menu)) {
            closeMenu();
            return;
        }
        openMenu(menu);
    }

    private void resetFilters() {
        closeMenu();
        storageFilter.reset();
        if (searchField != null) {
            searchField.setText("");
        }
        typedQuery = "";
        searchDelay = 0f;
        storage.reloadRows();
        storage.rebuildControls();
        storage.refreshAdvancedSearch();
    }

    void filtersChanged() {
        Object openMenu = filterMenu.openMenuId();
        storage.rebuildControls();
        if (openMenu instanceof Menu menu) {
            openMenu(menu);
        }
    }

    private void openMenu(Menu menu) {
        List<Menu> menus = menus();
        int menuIndex = menus.indexOf(menu);
        if (menuIndex < 0 || storage.isConfirmOpen()) {
            return;
        }
        storage.forgetHover();
        FilterMenu.Anchor anchor = vanillaTabAnchors.get(menu);
        if (anchor == null) {
            int columns = controlColumns(menus);
            float buttonWidth = menuButtonWidth(columns);
            float buttonLeft = HoloPanel.PAD + (menuIndex % columns) * (buttonWidth + HoloPanel.GAP);
            float buttonTop = controlsTop() + (menuIndex / columns) * (ChipFlow.CHIP_HEIGHT + HoloPanel.GAP);
            anchor = new FilterMenu.Anchor(buttonLeft, buttonTop + ChipFlow.CHIP_HEIGHT + HoloPanel.LINE_PAD, buttonWidth);
        }
        filterMenu.open(storage.panelRoot, storage.panelWidth, storage.panelHeight, menu, anchor, menuOptions(menu));
        syncMenuButtons();
        storage.refreshOpacity();
    }

    void closeMenu() {
        filterMenu.close();
        syncMenuButtons();
    }

    private void syncMenuButtons() {
        menuButtons.forEach((menu, button) -> showActive(button, filterMenu.isOpen(menu)));
    }

    void syncAdvancedSearchButton() {
        if (advancedSearchButton != null) {
            showActive(advancedSearchButton, storage.advancedSearchShown());
        }
    }

    void syncResetButton() {
        if (resetFiltersButton != null) {
            resetFiltersButton.setEnabled(!storageFilter.isDefault(storage.offersAdvancedSearch()));
        }
    }

    private void showActive(ButtonAPI button, boolean active) {
        if (!storage.looksVanilla()) {
            button.setChecked(active);
        } else if (active && !button.isHighlighted()) {
            button.highlight();
        } else if (!active && button.isHighlighted()) {
            button.unhighlight();
        }
    }

    void buildSearch() {
        CustomPanelAPI panelRoot = storage.panelRoot;
        float searchWidth = storage.looksVanilla() ? storage.innerWidth() - DisassemblySelection.widestModeButton() - HoloPanel.GAP : storage.innerWidth();
        TooltipMakerAPI element = panelRoot.createUIElement(searchWidth, FIELD_HEIGHT, false);
        VanillaText.plainPara(element, Translation.text("ui.socketStorage.search"), 0f, Misc.getGrayColor())
                .getPosition().inTL(0f, HoloPanel.LINE_PAD * 2f);
        element.addTooltipToPrevious(GameTextTooltip.plain(SEARCH_TOOLTIP_WIDTH, Translation.text("ui.socketStorage.search.tooltip")),
                TooltipMakerAPI.TooltipLocation.BELOW);
        searchField = element.addTextField(searchWidth - LABEL_WIDTH, FIELD_HEIGHT, Fonts.DEFAULT_SMALL, 0f);
        searchField.getPosition().inTL(LABEL_WIDTH, 0f);
        searchField.setText(storageFilter.query);
        typedQuery = storageFilter.query;
        panelRoot.addUIElement(element).inTL(HoloPanel.PAD, storage.headerBottom() + HoloPanel.GAP);
        searchRowElement = element;
    }

    float rebuild() {
        if (storage.looksVanilla()) {
            rebuildVanillaTabs();
            return controlsTop();
        }
        List<Menu> menus = menus();
        int columns = controlColumns(menus);
        int rows = (controlSlots(menus) + columns - 1) / columns;
        float buttonWidth = menuButtonWidth(columns);
        TooltipMakerAPI element = storage.panelRoot.createUIElement(storage.innerWidth(), ChipFlow.height(rows), false);
        ChipFlow.Colors colors = ChipFlow.Colors.player();
        menuButtons.clear();
        for (int index = 0; index < menus.size(); index++) {
            Menu menu = menus.get(index);
            ButtonAPI menuButton = element.addAreaCheckbox(menuButtonLabel(menu, buttonWidth), new MenuButton(menu), colors.base(), colors.dark(),
                    colors.bright(), buttonWidth, ChipFlow.CHIP_HEIGHT, 0f);
            menuButton.getPosition().inTL((index % columns) * (buttonWidth + HoloPanel.GAP), (index / columns) * (ChipFlow.CHIP_HEIGHT + HoloPanel.GAP));
            menuButtons.put(menu, menuButton);
        }
        resetFiltersButton = element.addAreaCheckbox(Translation.text("ui.socketStorage.resetFilters"), Control.RESET_FILTERS, colors.base(),
                colors.dark(), colors.bright(), buttonWidth, ChipFlow.CHIP_HEIGHT, 0f);
        resetFiltersButton.getPosition().inTL((columns - 1) * (buttonWidth + HoloPanel.GAP), (rows - 1) * (ChipFlow.CHIP_HEIGHT + HoloPanel.GAP));
        advancedSearchButton = null;
        if (storage.offersAdvancedSearch()) {
            advancedSearchButton = element.addAreaCheckbox(Translation.text("ui.advancedSearch.button"), Control.ADVANCED_SEARCH, colors.base(),
                    colors.dark(), colors.bright(), buttonWidth, ChipFlow.CHIP_HEIGHT, 0f);
            advancedSearchButton.getPosition().inTL((columns - 2) * (buttonWidth + HoloPanel.GAP), (rows - 1) * (ChipFlow.CHIP_HEIGHT + HoloPanel.GAP));
            syncAdvancedSearchButton();
        }
        syncMenuButtons();
        controlsElement = storage.replaceElement(controlsElement, element, HoloPanel.PAD, controlsTop());
        return controlsTop() + ChipFlow.rowsHeight(rows);
    }

    private void rebuildVanillaTabs() {
        VanillaLook look = storage.vanillaLook();
        float panelWidth = storage.panelWidth;
        TooltipMakerAPI element = storage.panelRoot.createUIElement(panelWidth, HoloPanel.VANILLA_TAB_HEIGHT, false);
        menuButtons.clear();
        vanillaTabAnchors.clear();
        float tabLeft = 0f;
        for (Menu menu : menus()) {
            String label = menuButtonLabel(menu, HoloPanel.VANILLA_TAB_WIDTH);
            float tabWidth = vanillaTabWidth(label);
            boolean sort = menu == Menu.SORT;
            ButtonAPI tab = element.addButton(label, new MenuButton(menu), look.base(), look.dark(), sort ? Alignment.RMID : Alignment.MID,
                    sort ? CutStyle.BL_TR : CutStyle.TOP, tabWidth, sort ? HoloPanel.VANILLA_TAB_HEIGHT - 1f : HoloPanel.VANILLA_TAB_HEIGHT, 0f);
            tab.setHighlightBrightness(HoloPanel.VANILLA_TAB_HIGHLIGHT);
            float left = sort ? panelWidth - tabWidth : tabLeft;
            tab.getPosition().inTL(left, 0f);
            vanillaTabAnchors.put(menu, new FilterMenu.Anchor(left, HoloPanel.VANILLA_TAB_HEIGHT + HoloPanel.LINE_PAD, tabWidth));
            menuButtons.put(menu, tab);
            if (!sort) {
                tabLeft += tabWidth + HoloPanel.VANILLA_TAB_GAP;
            }
        }
        advancedSearchButton = null;
        if (storage.offersAdvancedSearch()) {
            String label = Translation.text("ui.advancedSearch.button");
            float tabWidth = vanillaTabWidth(label);
            advancedSearchButton = element.addButton(label, Control.ADVANCED_SEARCH, look.base(), look.dark(), Alignment.MID, CutStyle.TOP, tabWidth,
                    HoloPanel.VANILLA_TAB_HEIGHT, 0f);
            advancedSearchButton.setHighlightBrightness(HoloPanel.VANILLA_TAB_HIGHLIGHT);
            advancedSearchButton.getPosition().inTL(tabLeft, 0f);
            tabLeft += tabWidth + HoloPanel.VANILLA_TAB_GAP;
            syncAdvancedSearchButton();
        }
        String resetLabel = Translation.text("ui.socketStorage.resetFilters");
        resetFiltersButton = element.addButton(resetLabel, Control.RESET_FILTERS, look.base(), look.dark(), Alignment.MID, CutStyle.TOP,
                vanillaTabWidth(resetLabel), HoloPanel.VANILLA_TAB_HEIGHT, 0f);
        resetFiltersButton.getPosition().inTL(tabLeft, 0f);
        syncMenuButtons();
        controlsElement = storage.replaceElement(controlsElement, element, 0f, 0f);
    }

    private static float vanillaTabWidth(String label) {
        return Math.max(HoloPanel.VANILLA_TAB_WIDTH, Global.getSettings().computeStringWidth(label, Fonts.ORBITRON_12) + BUTTON_TEXT_PADDING);
    }

    private List<Menu> menus() {
        return List.of(Menu.values());
    }

    private int controlSlots(List<Menu> menus) {
        return menus.size() + (storage.offersAdvancedSearch() ? 2 : 1);
    }

    private int controlColumns(List<Menu> menus) {
        int slotCount = controlSlots(menus);
        float oneRowWidth = slotCount * MIN_MENU_BUTTON_WIDTH + (slotCount - 1) * HoloPanel.GAP;
        return storage.innerWidth() >= oneRowWidth ? slotCount : Math.min(slotCount, NARROW_MENU_COLUMNS);
    }

    private float menuButtonWidth(int columns) {
        return (storage.innerWidth() - (columns - 1) * HoloPanel.GAP) / columns;
    }

    private float controlsTop() {
        return storage.headerBottom() + HoloPanel.GAP + FIELD_HEIGHT + HoloPanel.GAP;
    }

    private List<FilterMenu.Option> menuOptions(Menu menu) {
        return switch (menu) {
            case STATUS -> Arrays.stream(ItemStorageFilter.Status.values()).map(status -> new FilterMenu.Option(statusLabel(status),
                    new StatusChip(status), ChipFlow.Colors.player(), storageFilter.statuses.contains(status), null)).toList();
            case RARITY -> FilterMenu.rarityOptions(storageFilter.rarities, RarityChip::new);
            case TYPE -> FilterMenu.typeOptions(storage.typeChoices(), storageFilter, TypeChip::new);
            case SORT -> Arrays.stream(ItemStorageFilter.Sort.values()).map(sort -> new FilterMenu.Option(Translation.text(sortKey(sort)),
                    new SortChip(sort), ChipFlow.Colors.player(), storageFilter.sort == sort, Translation.text(sortKey(sort) + ".tooltip"))).toList();
        };
    }

    private String menuButtonLabel(Menu menu, float buttonWidth) {
        List<String> chosenLabels = switch (menu) {
            case STATUS -> FilterMenu.chosenLabels(Arrays.asList(ItemStorageFilter.Status.values()), storageFilter.statuses,
                    ItemStorageFilterBar::statusLabel);
            case RARITY -> FilterMenu.chosenLabels(Arrays.asList(ItemRarity.values()), storageFilter.rarities, ItemRarity::displayName);
            case TYPE -> StorageType.chosenLabels(storage.typeChoices(), storageFilter);
            case SORT -> List.of(Translation.text(sortKey(storageFilter.sort)));
        };
        return FilterMenu.buttonLabel("ui.socketStorage.menu." + menu.name().toLowerCase(Locale.ROOT), chosenLabels, buttonWidth);
    }

    private static String sortKey(ItemStorageFilter.Sort sort) {
        return "ui.socketStorage.sort." + sort.name().toLowerCase(Locale.ROOT);
    }

    private static String statusLabel(ItemStorageFilter.Status status) {
        return Translation.text("ui.socketStorage.status." + status.name().toLowerCase(Locale.ROOT));
    }
}
