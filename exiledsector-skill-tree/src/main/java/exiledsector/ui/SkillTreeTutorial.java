package exiledsector.ui;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.skills.progression.SkillNodeOpCost;
import exiledsector.ui.node.TreeAllocationSession;
import exiledsector.ui.tutorial.Tutorial;
import exiledsector.ui.tutorial.TutorialAction;
import exiledsector.ui.tutorial.TutorialFocus;
import exiledsector.ui.tutorial.TutorialStep;

import java.util.ArrayList;
import java.util.List;

final class SkillTreeTutorial {

    static final String ID = "skillTree";
    static final int VERSION = 1;
    private static final String KEY_PREFIX = "ui.tutorial.skillTree.";

    private final SkillTreeTutorialScreen screen;
    private final TutorialTreeNodes nodes;
    private final TreeAllocationSession session;
    private final SkillTreeChrome chrome;
    private final SkillTreeStatPanel statPanel;
    private SkillNode shownNotable;
    private boolean pannedToNotable;
    private boolean openedStatPanel;

    SkillTreeTutorial(String memberId, SkillTreeTutorialScreen screen, TreeAllocationSession session, SkillTreeChrome chrome,
                      SkillTreeStatPanel statPanel) {
        this.screen = screen;
        this.nodes = new TutorialTreeNodes(memberId, screen, session);
        this.session = session;
        this.chrome = chrome;
        this.statPanel = statPanel;
    }

    Tutorial build() {
        return new Tutorial(ID, VERSION, List.of(
                step("welcome", TutorialFocus.NO_HIGHLIGHT),
                step("root", () -> screen.nodeBounds(session.getStartingRoot())),
                step("allocate", this::frontierBounds).withAction(new AllocateOne()).onLeaving(session::closeChoicePicker),
                step("notables", this::notableBounds).onEntering(this::showNotable).onLeaving(this::leaveNotable),
                TutorialStep.of(() -> title("readouts"), this::readoutParagraphs, () -> chrome.readoutBounds(screen.canvasPosition())),
                step("stats", chrome::statPanelBounds).onEntering(() -> openedStatPanel = statPanel.openCompact())
                        .onLeaving(this::closeOpenedStatPanel),
                step("search", () -> chrome.searchBarBounds(screen.canvasPosition(), screen.mode())),
                step("templates", () -> chrome.templateBarBounds(screen.mode())),
                step("ships", () -> chrome.shipCardFrame(screen.canvasPosition()))));
    }

    private static TutorialStep step(String name, TutorialFocus focus) {
        return TutorialStep.of(() -> title(name), () -> List.of(Translation.styled(KEY_PREFIX + name + ".body")), focus);
    }

    private static String title(String name) {
        return Translation.text(KEY_PREFIX + name + ".title");
    }

    private List<StyledText> readoutParagraphs() {
        return List.of(Translation.msg(KEY_PREFIX + "readouts.body")
                .arg("frigate", SkillNodeOpCost.perNode(HullSize.FRIGATE))
                .arg("destroyer", SkillNodeOpCost.perNode(HullSize.DESTROYER))
                .arg("cruiser", SkillNodeOpCost.perNode(HullSize.CRUISER))
                .arg("capital", SkillNodeOpCost.perNode(HullSize.CAPITAL_SHIP))
                .arg("maxNodes", ShipLevelConfig.maxAllocatedNodes())
                .styled());
    }

    private ScreenRect frontierBounds() {
        ScreenRect bounds = ScreenRect.NONE;
        for (ScreenRect nodeBounds : nodes.onScreenBounds(nodes.frontier())) {
            bounds = bounds.union(nodeBounds);
        }
        return bounds.isEmpty() ? null : bounds;
    }

    private ScreenRect notableBounds() {
        SkillNode notable = shownNotable != null ? shownNotable : nearestNotable();
        return notable == null ? null : screen.nodeBounds(notable);
    }

    private SkillNode nearestNotable() {
        return nodes.nearest(node -> node.getType().getTier() == SkillTier.NOTABLE && !session.isAllocated(node));
    }

    private void showNotable() {
        shownNotable = nearestNotable();
        ScreenRect bounds = shownNotable == null ? null : screen.nodeBounds(shownNotable);
        pannedToNotable = bounds != null && !nodes.isOnScreen(bounds);
        if (pannedToNotable) {
            screen.panTo(shownNotable);
        }
    }

    private void leaveNotable() {
        shownNotable = null;
        if (pannedToNotable) {
            pannedToNotable = false;
            screen.panTo(session.getStartingRoot());
        }
    }

    private void closeOpenedStatPanel() {
        if (openedStatPanel) {
            openedStatPanel = false;
            statPanel.close();
        }
    }

    private final class AllocateOne implements TutorialAction {

        private final List<ScreenRect> clickableBounds = new ArrayList<>();
        private int allocatedAtStart;

        @Override
        public void begin() {
            allocatedAtStart = session.allocatedNodeCount();
            clickableBounds.clear();
        }

        @Override
        public void refocus() {
            clickableBounds.clear();
            clickableBounds.addAll(nodes.onScreenBounds(nodes.frontier()));
        }

        @Override
        public boolean passesClickAt(float x, float y) {
            if (screen.choicePickerOptionAt(x, y)) {
                return true;
            }
            for (ScreenRect nodeBounds : clickableBounds) {
                if (nodeBounds.contains(x, y)) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean isDone() {
            return session.allocatedNodeCount() > allocatedAtStart;
        }
    }
}
