package exiledsector.ui.inspect;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CustomUIPanelPlugin;
import com.fs.starfarer.api.campaign.CustomVisualDialogDelegate;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.ScrollPanelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.effects.NpcFleetLeveller;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Style;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.skills.tags.ThemeTags;
import exiledsector.ui.ShipCardClickTarget;
import exiledsector.ui.VanillaText;
import org.lwjgl.input.Keyboard;

import java.util.ArrayList;
import java.util.List;

public class NpcFleetInspectDialog implements CustomVisualDialogDelegate {

    public static final float HEIGHT = 620f;
    static final float COLUMN_WIDTH = 720f;
    static final float COLUMN_GAP = 20f;
    static final float SCREEN_MARGIN = 120f;
    private static final float SCROLLBAR_ALLOWANCE = 20f;
    private static final float PAD = 10f;
    private static final float LINE_PAD = 3f;
    private static final float BUTTON_HEIGHT = 25f;
    private static final float BUTTON_WIDTH = 160f;
    private static final String CLOSE = "exiledSector_inspectClose";

    private final List<CampaignFleetAPI> fleets;
    private final Runnable onDismissed;
    private final List<ShipCardClickTarget> clickTargets = new ArrayList<>();
    private DialogCallbacks dialogCallbacks;

    public NpcFleetInspectDialog(List<CampaignFleetAPI> fleets, Runnable onDismissed) {
        this.fleets = List.copyOf(fleets);
        this.onDismissed = onDismissed;
    }

    @Override
    public void init(CustomPanelAPI dialogPanel, DialogCallbacks dialogCallbacks) {
        this.dialogCallbacks = dialogCallbacks;
        I18n.forGameText(() -> buildPanel(dialogPanel));
    }

    public static float width() {
        return widthFor(columnsFor(Global.getSettings().getScreenWidth()));
    }

    static int columnsFor(float screenWidth) {
        return screenWidth >= widthFor(2) + SCREEN_MARGIN ? 2 : 1;
    }

    static float widthFor(int columns) {
        return COLUMN_WIDTH * columns + COLUMN_GAP * (columns - 1);
    }

    private void buildPanel(CustomPanelAPI dialogPanel) {
        float panelWidth = dialogPanel.getPosition().getWidth();
        float panelHeight = dialogPanel.getPosition().getHeight();
        Integer playerAverageLevel = playerAverageLevel();

        TooltipMakerAPI contentElement = dialogPanel.createUIElement(panelWidth, panelHeight - BUTTON_HEIGHT - PAD * 2f, true);
        for (CampaignFleetAPI fleet : fleets) {
            addFleet(dialogPanel, contentElement, fleet, panelWidth - SCROLLBAR_ALLOWANCE, playerAverageLevel);
        }
        dialogPanel.addUIElement(contentElement).inTL(0f, 0f);
        ScrollPanelAPI scroller = contentElement.getExternalScroller();
        PositionAPI visibleArea = scroller != null ? scroller.getPosition() : contentElement.getPosition();
        for (ShipCardClickTarget clickTarget : clickTargets) {
            clickTarget.clipTo(visibleArea);
        }

        TooltipMakerAPI buttonsElement = dialogPanel.createUIElement(panelWidth, BUTTON_HEIGHT, false);
        buttonsElement.addButton(Translation.text("inspect.close"), CLOSE, BUTTON_WIDTH, BUTTON_HEIGHT, 0f);
        dialogPanel.addUIElement(buttonsElement).inBL((panelWidth - BUTTON_WIDTH) / 2f, PAD);
    }

    private void addFleet(CustomPanelAPI dialogPanel, TooltipMakerAPI contentElement, CampaignFleetAPI fleet, float contentWidth,
                          Integer playerAverageLevel) {
        List<FleetMemberAPI> allMembers = fleet.getFleetData().getMembersListCopy();
        List<ShipEntry> shipEntries = new ArrayList<>();
        for (FleetMemberAPI member : allMembers) {
            ShipTreeLookup.ShipTree shipTree = ShipTreeLookup.isLevelledNpc(member) ? ShipTreeLookup.find(member) : null;
            if (shipTree != null) {
                shipEntries.add(new ShipEntry(member, shipTree, shownLevel(shipTree)));
            }
        }
        contentElement.addSectionHeading(fleet.getFullName(), Alignment.MID, PAD);
        NpcFleetOverview overview = NpcFleetOverview.of(fleetShips(shipEntries));
        if (overview != null) {
            addOverview(contentElement, overview, playerAverageLevel);
        }
        VanillaText.addPara(contentElement, Translation.msg("inspect.levelledShips").arg("levelled", shipEntries.size())
                .arg("total", allMembers.size()).styled(), PAD, Misc.getTextColor());
        int unassessed = NpcFleetLeveller.unassessedCount(fleet);
        if (unassessed > 0) {
            VanillaText.addPara(contentElement, Translation.msg("inspect.unassessed").count(unassessed).styled(), LINE_PAD, Misc.getGrayColor());
        }
        addItems(dialogPanel, contentElement, shipEntries, contentWidth);
        if (shipEntries.isEmpty()) {
            return;
        }
        List<NpcShipGrid.Cell> cells = new ArrayList<>();
        for (ShipEntry shipEntry : shipEntries) {
            cells.add(new NpcShipGrid.Cell(shipEntry.member(), shipEntry.level()));
        }
        VanillaText.plainPara(contentElement, Translation.text("inspect.ships"), PAD, Misc.getBasePlayerColor());
        contentElement.addCustom(NpcShipGrid.create(cells, contentWidth, fleet.getFaction().getBaseUIColor(), clickTargets), PAD / 2f);
    }

    private static void addOverview(TooltipMakerAPI contentElement, NpcFleetOverview overview, Integer playerAverageLevel) {
        String doctrineName = NpcBuildLabel.roleName(overview.doctrineRoleId());
        if (doctrineName != null) {
            VanillaText.addPara(contentElement, Translation.msg("inspect.doctrine").arg("role", StyledText.styled(doctrineName, Style.HIGHLIGHT))
                    .styled(), PAD, Misc.getTextColor());
        }
        List<StyledText> roleCounts = new ArrayList<>();
        overview.shipsByRole().forEach((roleId, count) -> {
            String roleName = NpcBuildLabel.roleName(roleId);
            if (roleName != null) {
                roleCounts.add(Translation.msg("inspect.roleCount").arg("count", count).arg("role", roleName).styled());
            }
        });
        if (!roleCounts.isEmpty()) {
            VanillaText.addPara(contentElement, Translation.msg("inspect.roles").arg("roles", Translation.list(roleCounts)).styled(), LINE_PAD,
                    Misc.getTextColor());
        }
        List<StyledText> themeNames = new ArrayList<>();
        for (String theme : overview.mainThemes()) {
            themeNames.add(StyledText.styled(ThemeTags.displayName(theme), Style.HIGHLIGHT));
        }
        if (!themeNames.isEmpty()) {
            VanillaText.addPara(contentElement, Translation.msg("inspect.themes").arg("themes", Translation.list(themeNames)).styled(), LINE_PAD,
                    Misc.getTextColor());
        }
        if (overview.flagshipLevel() != null) {
            VanillaText.addPara(contentElement, Translation.msg("inspect.flagshipLevel").arg("level", overview.flagshipLevel()).styled(), LINE_PAD,
                    Misc.getTextColor());
        }
        StyledText average = StyledText.styled(String.valueOf(overview.averageLevel()),
                NpcFleetOverview.averageStyle(overview.averageLevel(), playerAverageLevel));
        VanillaText.addPara(contentElement, Translation.msg(playerAverageLevel == null ? "inspect.levels" : "inspect.levelsCompared")
                .arg("lowest", overview.lowestLevel()).arg("highest", overview.highestLevel()).arg("average", average)
                .arg("player", playerAverageLevel == null ? 0 : playerAverageLevel).styled(), LINE_PAD, Misc.getTextColor());
    }

    private static List<NpcFleetOverview.FleetShip> fleetShips(List<ShipEntry> shipEntries) {
        List<NpcFleetOverview.FleetShip> fleetShips = new ArrayList<>();
        for (ShipEntry shipEntry : shipEntries) {
            FleetMemberAPI member = shipEntry.member();
            fleetShips.add(new NpcFleetOverview.FleetShip(shipEntry.shipTree().buildRoleId(), shipEntry.level(), member.getDeploymentPointsCost(),
                    NpcBuildLabel.themeCounts(shipEntry.shipTree().skillData()), member.isFlagship()));
        }
        return fleetShips;
    }

    private static Integer playerAverageLevel() {
        CampaignFleetAPI playerFleet = Global.getSector().getPlayerFleet();
        if (playerFleet == null || playerFleet.getFleetData() == null) {
            return null;
        }
        List<NpcFleetOverview.FleetShip> playerShips = new ArrayList<>();
        for (FleetMemberAPI member : playerFleet.getFleetData().getMembersListCopy()) {
            ShipTreeLookup.ShipTree shipTree = ShipTreeLookup.find(member);
            if (shipTree != null) {
                playerShips.add(NpcFleetOverview.FleetShip.levelOnly(shownLevel(shipTree), member.getDeploymentPointsCost()));
            }
        }
        return NpcFleetOverview.averageLevel(playerShips);
    }

    private static int shownLevel(ShipTreeLookup.ShipTree shipTree) {
        return Math.min(shipTree.skillData().getLevel(), ShipLevelConfig.maxLevel());
    }

    private static void addItems(CustomPanelAPI dialogPanel, TooltipMakerAPI contentElement, List<ShipEntry> shipEntries,
                                 float stripWidth) {
        List<ItemIconStrip.Entry> stripEntries = new ArrayList<>();
        for (ShipEntry shipEntry : shipEntries) {
            List<StyledText> footer = List.of(Translation.msg("inspect.socketable.installedIn").arg("ship", shipTitle(shipEntry.member())).styled(),
                    Translation.styled("inspect.socketable.drops"));
            for (String itemId : shipEntry.shipTree().skillData().getInstalledItemIds()) {
                Item item = ItemStore.lookup(itemId);
                if (item != null) {
                    stripEntries.add(new ItemIconStrip.Entry(item, shipEntry.member().getHullSpec().getHullSize(), footer));
                }
            }
        }
        if (stripEntries.isEmpty()) {
            return;
        }
        VanillaText.plainPara(contentElement, Translation.text("inspect.socketables"), PAD, Misc.getBasePlayerColor());
        contentElement.addCustom(ItemIconStrip.create(dialogPanel, stripWidth, stripEntries), PAD / 2f);
    }

    private record ShipEntry(FleetMemberAPI member, ShipTreeLookup.ShipTree shipTree, int level) {
    }

    private static String shipTitle(FleetMemberAPI member) {
        String hullName = member.getHullSpec().getHullNameWithDashClass();
        String shipName = member.getShipName();
        return shipName == null || shipName.isBlank() ? hullName
                : Translation.msg("inspect.shipTitle").arg("name", shipName).arg("hull", hullName).text();
    }

    @Override
    public CustomUIPanelPlugin getCustomPanelPlugin() {
        return new BaseCustomUIPanelPlugin() {
            @Override
            public void buttonPressed(Object buttonId) {
                if (CLOSE.equals(buttonId)) {
                    close();
                }
            }

            @Override
            public void processInput(List<InputEventAPI> events) {
                for (InputEventAPI event : events) {
                    if (!event.isConsumed() && event.isKeyboardEvent() && event.getEventValue() == Keyboard.KEY_ESCAPE) {
                        if (event.isKeyDownEvent()) {
                            close();
                        }
                        event.consume();
                    }
                }
            }
        };
    }

    private void close() {
        if (dialogCallbacks != null) {
            dialogCallbacks.dismissDialog();
        }
    }

    @Override
    public float getNoiseAlpha() {
        return 0f;
    }

    @Override
    public void advance(float amount) {
    }

    @Override
    public void reportDismissed(int option) {
        if (onDismissed != null) {
            onDismissed.run();
        }
    }
}
