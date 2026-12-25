package exiledsector.ui;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.PlayerFleet;
import exiledsector.effectsource.module.ModuleTrees;
import exiledsector.effectsource.ShipTreeSync;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.items.schematic.MasterSchematic;
import exiledsector.skills.shiptree.SkillDataResolver;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.skills.link.TreeLinks;
import exiledsector.ui.hyperspace.HyperspaceCamera;
import exiledsector.ui.perf.ScreenPerformance;
import exiledsector.ui.perf.TimedPanelPlugin;
import exiledsector.ui.refit.RefitButtonColumn;
import exiledsector.ui.refit.RefitButtonConfig;
import exiledsector.ui.refit.RefitFleetList;
import exiledsector.ui.refit.RefitModuleTabs;
import exiledsector.ui.refit.RefitPanelLauncher;
import exiledsector.ui.refit.RefitShipDisplay;
import exiledsector.ui.refit.RefitShipSwitch;
import lunalib.backend.ui.refit.RefitButtonAdder;
import lunalib.backend.ui.refit.RefitPanelBackgroundPlugin;
import lunalib.lunaRefit.LunaRefitManager;

import java.awt.Color;
import java.util.Collections;

public class SkillTreeRefitButton extends FullScreenRefitButton {

    static final String BUTTON_KEY = "ui.refitButton";
    public static final RefitButtonColumn.ButtonSpec COLUMN_BUTTON = new RefitButtonColumn.ButtonSpec("exiledSector_skillTreeButton",
            BUTTON_KEY, RefitButtonConfig::skillTreeKey, RefitButtonConfig::buttonUnderHullMods, () -> openPanel(null));
    static final float SHIP_CARD_ICON_SIZE = 128f;
    private static final ModuleTabParent SELECTED_PARENT = new ModuleTabParent(RefitFleetList::selectedMember);

    private ScreenPerformance shownPerformance;
    private SkillTreeCanvasPlugin shownCanvas;
    private MasterSchematicOffer shownOffer;
    private ModularShip carriedOnOpen;

    public static void addButton() {
        LunaRefitManager.addRefitButton(new SkillTreeRefitButton());
    }

    public static boolean openPanel(InputEventAPI event) {
        if (!SkillTreeSetting.enabled()) {
            return false;
        }
        RefitButtonAdder adder = RefitPanelLauncher.refitButtonAdder();
        if (adder != null && opensThroughParent(adder.getMember(), adder.getVariant())) {
            return openThroughParent(adder.getVariant());
        }
        return RefitPanelLauncher.open(SkillTreeRefitButton.class, event, SkillTreeRefitButton::background);
    }

    private static RefitPanelLauncher.Background background(RefitPanelLauncher.Context context) {
        RefitPanelBackgroundPlugin backgroundPlugin = new RefitPanelBackgroundPlugin(context.corePanel(), true);
        return new RefitPanelLauncher.Background(backgroundPlugin, backgroundPlugin::setPanel);
    }

    static boolean opensThroughParent(FleetMemberAPI member, ShipVariantAPI variant) {
        return RefitModuleTabs.isModuleTab(member) && !RefitModuleTabs.showsDockedShip(member, variant);
    }

    private static boolean openThroughParent(ShipVariantAPI moduleTabVariant) {
        FleetMemberAPI parent = RefitFleetList.selectedMember();
        String fleetVariantSlot = parent != null && ModuleTrees.active() ? ModuleTrees.slotHolding(parent.getId(), parent.getVariant(), moduleTabVariant) : null;
        return RefitShipSwitch.toModuleTabParent(shown -> openOnPart(shown, moduleTabVariant, fleetVariantSlot));
    }

    private static void openOnPart(RefitFleetList.Shown parentShown, ShipVariantAPI moduleTabVariant, String fleetVariantSlot) {
        FleetMemberAPI parent = parentShown.member();
        ShipVariantAPI parentVariant = parentShown.variant();
        String shownSlot = ModuleTrees.active() ? ModuleTrees.slotHolding(parent.getId(), parentVariant, moduleTabVariant) : null;
        String slotId = shownSlot != null ? shownSlot : fleetVariantSlot;
        FleetMemberAPI module = slotId == null ? null : ModuleTrees.moduleMember(parent, parentVariant, slotId);
        SkillTreeRefitButton button = module == null ? null
                : LunaRefitManager.getFirstButtonOfClass(SkillTreeRefitButton.class) instanceof SkillTreeRefitButton registered ? registered : null;
        if (button == null) {
            RefitPanelLauncher.open(SkillTreeRefitButton.class, null, parent, parentVariant, SkillTreeRefitButton::background);
            return;
        }
        button.carriedOnOpen = ModularShip.of(parent, parentVariant, null);
        try {
            RefitPanelLauncher.open(SkillTreeRefitButton.class, null, module, module.getVariant(), SkillTreeRefitButton::background);
        } finally {
            button.carriedOnOpen = null;
        }
    }


    @Override
    protected String buttonKey() {
        return BUTTON_KEY;
    }

    @Override
    protected String iconPath() {
        return "graphics/exiledSector/ui/skill_tree.png";
    }

    @Override
    protected boolean enabled() {
        return SkillTreeSetting.enabled();
    }

    @Override
    public boolean hasTooltip(FleetMemberAPI member, ShipVariantAPI variant, MarketAPI market) {
        return linkParent(member) != null || !treeOpen(member, variant);
    }

    @Override
    public void addTooltip(TooltipMakerAPI tooltip, FleetMemberAPI member, ShipVariantAPI variant, MarketAPI market) {
        FleetMemberAPI linkParent = linkParent(member);
        if (linkParent != null) {
            I18n.forGameText(() -> VanillaText.plainPara(tooltip, Translation.msg("ui.linkedTrees.refitButton").arg("ship", linkParent.getShipName())
                    .text(), 0f, Misc.getHighlightColor()));
            return;
        }
        I18n.forGameText(() -> VanillaText.plainPara(tooltip, Translation.text("masterSchematic.button.locked"), 0f, Misc.getNegativeHighlightColor()));
    }

    static FleetMemberAPI linkParent(FleetMemberAPI member) {
        if (member == null) {
            return null;
        }
        String treeOwnerId = ModuleTrees.isModule(member) ? ModuleTrees.parentIdOf(member.getId()) : member.getId();
        String parentId = TreeLinks.activeParentId(treeOwnerId);
        return parentId == null ? null : PlayerFleet.member(parentId);
    }

    static boolean treeOpen(FleetMemberAPI member, ShipVariantAPI variant) {
        return lockedTreeOwner(member, variant) == null;
    }

    static FleetMemberAPI lockedTreeOwner(FleetMemberAPI member, ShipVariantAPI variant) {
        if (!MasterSchematic.required() || member == null) {
            return null;
        }
        FleetMemberAPI owner = treeOwner(member, variant);
        if (owner == null) {
            return null;
        }
        ShipVariantAPI ownerVariant = owner == member ? variant : owner.getVariant();
        return MasterSchematic.treeOpen(SkillDataResolver.resolve(owner, ownerVariant)) ? null : owner;
    }

    private static FleetMemberAPI treeOwner(FleetMemberAPI member, ShipVariantAPI variant) {
        if (ModuleTrees.isModule(member)) {
            FleetMemberAPI parent = PlayerFleet.member(ModuleTrees.parentIdOf(member.getId()));
            return parent != null ? parent : member;
        }
        return opensThroughParent(member, variant) ? SELECTED_PARENT.of(member) : member;
    }

    @Override
    protected boolean opensOnModuleTab(FleetMemberAPI member, ShipVariantAPI variant) {
        return true;
    }

    @Override
    public void initPanel(CustomPanelAPI backgroundPanel, FleetMemberAPI member, ShipVariantAPI variant, MarketAPI market) {
        buildPanel(backgroundPanel, member, variant, market, null, carriedOnOpen, false);
    }

    @Override
    public void onPanelClose(FleetMemberAPI member, ShipVariantAPI variant, MarketAPI market) {
        super.onPanelClose(member, variant, market);
        forgetShownScreen();
    }

    private void forgetShownScreen() {
        if (shownOffer != null) {
            shownOffer.dismiss();
            shownOffer = null;
        }
        if (shownPerformance != null) {
            shownPerformance.closed();
            shownPerformance = null;
        }
        if (shownCanvas != null) {
            showModuleEditsOnParent(shownCanvas);
            shownCanvas.closed();
            ShownScreens.hidden(shownCanvas);
            shownCanvas = null;
        }
    }

    private static void showModuleEditsOnParent(SkillTreeCanvasPlugin canvas) {
        ModularShip modularShip = canvas.modularShip();
        if (modularShip != null && canvas.editedModuleTree()) {
            RefitShipDisplay.rebuildSlots(modularShip.parentMember(), modularShip.parentVariant());
        }
    }

    private void buildPanel(CustomPanelAPI backgroundPanel, FleetMemberAPI member, ShipVariantAPI variant, MarketAPI market,
                            HyperspaceCamera carriedCamera, ModularShip carriedShip, boolean carriedPartsExpanded) {
        forgetShownScreen();
        FleetMemberAPI linkParent = linkParent(member);
        if (linkParent != null) {
            openLinkParent(backgroundPanel, linkParent, market);
            return;
        }
        FleetMemberAPI lockedOwner = lockedTreeOwner(member, variant);
        if (lockedOwner != null) {
            shownOffer = MasterSchematicOffer.open(backgroundPanel, lockedOwner.getId(), () -> {
                if (lockedOwner != member) {
                    ShipTreeSync.memberChanged(lockedOwner, null);
                }
                buildPanel(backgroundPanel, member, variant, market, carriedCamera, carriedShip, carriedPartsExpanded);
            }, this::closePanel);
            return;
        }
        ScreenPerformance performance = ScreenPerformance.begin();
        try {
            SkillTreeCanvasPlugin canvasPlugin = buildTimedPanel(backgroundPanel, member, variant, market, carriedCamera, carriedShip, performance);
            canvasPlugin.carryShipPartsExpanded(carriedPartsExpanded);
            performance.opened("Skill tree");
            shownPerformance = performance;
            shownCanvas = canvasPlugin;
            ShownScreens.shown(canvasPlugin, this::closePanel);
        } finally {
            performance.abandonIfUnopened();
        }
    }

    private void openLinkParent(CustomPanelAPI backgroundPanel, FleetMemberAPI linkParent, MarketAPI market) {
        Global.getSector().addTransientScript(RefitShipSwitch.to(linkParent, shown -> {
            RefitButtonAdder adder = RefitPanelLauncher.refitButtonAdder();
            if (adder == null || adder.getActivePanel() != backgroundPanel) {
                return;
            }
            if (shown == null || shown.member() != linkParent) {
                closePanel();
                return;
            }
            buildPanel(backgroundPanel, shown.member(), shown.variant(), market, null, null, false);
        }));
    }

    private SkillTreeCanvasPlugin buildTimedPanel(CustomPanelAPI backgroundPanel, FleetMemberAPI member, ShipVariantAPI variant, MarketAPI market,
                                                  HyperspaceCamera carriedCamera, ModularShip carriedShip, ScreenPerformance performance) {
        RefitModuleTabs.adoptDockedShip(member, variant);
        ModularShip modularShip = ModularShip.of(member, variant, carriedShip);
        float panelWidth = getPanelWidth(member, variant);
        float panelHeight = getPanelHeight(member, variant);
        CustomPanelAPI contentPanel = Global.getSettings().createCustom(panelWidth, panelHeight, null);
        backgroundPanel.addComponent(contentPanel).inTL(0f, 0f);

        TooltipMakerAPI shipCard = contentPanel.createUIElement(SHIP_CARD_ICON_SIZE, SHIP_CARD_ICON_SIZE, false);
        shipCard.addShipList(1, 1, SHIP_CARD_ICON_SIZE, new Color(0, 0, 0, 0), Collections.singletonList(member), 0f);
        float shipCardHeight = shipCard.getPrev().getPosition().getHeight();

        TooltipMakerAPI canvasElement = contentPanel.createUIElement(panelWidth, panelHeight, false);
        contentPanel.addUIElement(canvasElement);
        canvasElement.getPosition().inTL(0f, 0f);

        boolean[] switching = {false};
        SkillTreeCanvasPlugin[] canvasHolder = new SkillTreeCanvasPlugin[1];
        SkillTreeCanvasPlugin canvasPlugin = new SkillTreeCanvasPlugin(member, variant, shipCardHeight, this, contentPanel, target -> {
            if (!switching[0]) {
                switching[0] = true;
                switchShip(backgroundPanel, contentPanel, canvasHolder[0], target, market);
            }
        }, modularShip, slotId -> {
            if (switching[0] || modularShip == null) {
                return false;
            }
            switching[0] = swapPart(backgroundPanel, contentPanel, canvasHolder[0], modularShip, slotId, market);
            return switching[0];
        });
        canvasHolder[0] = canvasPlugin;
        canvasPlugin.carryCamera(carriedCamera);
        CustomPanelAPI canvasPanel = Global.getSettings().createCustom(panelWidth, panelHeight, new TimedPanelPlugin(canvasPlugin, performance));
        canvasElement.addCustom(canvasPanel, 0f).getPosition().inTL(0f, 0f);

        contentPanel.addUIElement(shipCard);
        shipCard.getPosition().inBL(ChromeMetrics.EDGE_MARGIN, ChromeMetrics.EDGE_MARGIN);
        canvasPlugin.setShipCard(shipCard);

        float frameOutset = SkillTreeChrome.SHIP_CARD_FRAME_OUTSET;
        ShipCardClickTarget cardClickTarget = new ShipCardClickTarget(canvasPlugin::toggleShipList, canvasPlugin::shipListAvailable, false);
        cardClickTarget.showTooltip(ShipCardTooltip.takeFrom(shipCard.getPrev(), member, contentPanel), canvasPlugin::shipListAvailable);
        contentPanel.addComponent(Global.getSettings().createCustom(SHIP_CARD_ICON_SIZE + frameOutset * 2f,
                shipCardHeight + frameOutset * 2f, cardClickTarget)).inBL(ChromeMetrics.EDGE_MARGIN - frameOutset,
                ChromeMetrics.EDGE_MARGIN - frameOutset);
        return canvasPlugin;
    }

    private void switchShip(CustomPanelAPI backgroundPanel, CustomPanelAPI contentPanel, SkillTreeCanvasPlugin outgoingCanvas,
                            FleetMemberAPI target, MarketAPI market) {
        showModuleEditsOnParent(outgoingCanvas);
        Global.getSector().addTransientScript(RefitShipSwitch.to(target, shown -> {
            RefitButtonAdder adder = RefitPanelLauncher.refitButtonAdder();
            if (adder == null || adder.getActivePanel() != backgroundPanel) {
                return;
            }
            if (shown == null) {
                closePanel();
                return;
            }
            HyperspaceCamera carriedCamera = outgoingCanvas.rememberedCamera();
            backgroundPanel.removeComponent(contentPanel);
            buildPanel(backgroundPanel, shown.member(), shown.variant(), market, carriedCamera, null, false);
        }));
    }

    private static FleetMemberAPI partMember(ModularShip modularShip, String slotId) {
        if (slotId == null) {
            return modularShip.parentMember();
        }
        return modularShip.holdsDockedShip(slotId) ? ModuleTrees.dockedMember(modularShip.parentMember(), modularShip.parentVariant(), slotId)
                : ModuleTrees.moduleMember(modularShip.parentMember(), modularShip.parentVariant(), slotId);
    }

    private boolean swapPart(CustomPanelAPI backgroundPanel, CustomPanelAPI contentPanel, SkillTreeCanvasPlugin outgoingCanvas,
                             ModularShip modularShip, String slotId, MarketAPI market) {
        FleetMemberAPI target = partMember(modularShip, slotId);
        if (target == null) {
            return false;
        }
        ShipVariantAPI targetVariant = slotId == null ? modularShip.parentVariant() : target.getVariant();
        Global.getSector().addTransientScript(new RefitShipSwitch(target, RefitButtonAdder::getRequiresVariantUpdate,
                member -> new RefitFleetList.Shown(member, targetVariant), shown -> {
            RefitButtonAdder adder = RefitPanelLauncher.refitButtonAdder();
            if (adder == null || adder.getActivePanel() != backgroundPanel) {
                return;
            }
            HyperspaceCamera carriedCamera = outgoingCanvas.rememberedCamera();
            boolean partsExpanded = outgoingCanvas.shipPartsExpanded();
            backgroundPanel.removeComponent(contentPanel);
            buildPanel(backgroundPanel, shown.member(), shown.variant(), market, carriedCamera, modularShip, partsExpanded);
        }));
        return true;
    }
}
