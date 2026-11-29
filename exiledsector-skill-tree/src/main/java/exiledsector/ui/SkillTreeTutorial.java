package exiledsector.ui;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.ui.PositionAPI;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.ExoshipNodes;
import exiledsector.skills.ResearchStationNodes;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.skills.progression.SkillNodeOpCost;
import exiledsector.ui.node.TreeAllocationSession;
import exiledsector.ui.tutorial.Tutorial;
import exiledsector.ui.tutorial.TutorialAction;
import exiledsector.ui.tutorial.TutorialFocus;
import exiledsector.ui.tutorial.TutorialStep;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class SkillTreeTutorial {

    static final String ID = "skillTree";
    static final int VERSION = 1;
    private static final String KEY_PREFIX = "ui.tutorial.skillTree.";
    private static final float ON_SCREEN_MARGIN = 120f;

    interface Screen {

        PositionAPI canvasPosition();

        CanvasMode mode();

        ScreenRect nodeBounds(SkillNode node);

        boolean choicePickerOptionAt(float x, float y);

        void panTo(SkillNode node);
    }

    private final String memberId;
    private final Screen screen;
    private final TreeAllocationSession session;
    private final SkillTreeChrome chrome;
    private final SkillTreeStatPanel statPanel;
    private SkillNode shownNotable;
    private boolean pannedToNotable;
    private boolean openedStatPanel;

    SkillTreeTutorial(String memberId, Screen screen, TreeAllocationSession session, SkillTreeChrome chrome, SkillTreeStatPanel statPanel) {
        this.memberId = memberId;
        this.screen = screen;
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
        for (ScreenRect nodeBounds : onScreenFrontierBounds()) {
            bounds = bounds.union(nodeBounds);
        }
        return bounds.isEmpty() ? null : bounds;
    }

    private List<ScreenRect> onScreenFrontierBounds() {
        List<ScreenRect> found = new ArrayList<>();
        for (SkillNode node : frontier()) {
            ScreenRect nodeBounds = screen.nodeBounds(node);
            if (nodeBounds != null && isOnScreen(nodeBounds)) {
                found.add(nodeBounds);
            }
        }
        return found;
    }

    private List<SkillNode> frontier() {
        Set<SkillNode> found = new LinkedHashSet<>();
        for (String allocatedId : allocatedNodeIds()) {
            for (SkillNode neighbour : SkillTree.topology().drawnNeighbours(allocatedId)) {
                if (isOpen(neighbour) && !session.isAllocated(neighbour)) {
                    found.add(neighbour);
                }
            }
        }
        return new ArrayList<>(found);
    }

    private boolean isOpen(SkillNode node) {
        SkillTier tier = node.getType().getTier();
        return tier != SkillTier.ROOT && tier != SkillTier.SOCKET && !session.isHidden(node) && !session.isConcealed(node) && !session.isLocked(node)
                && !ExoshipNodes.isExoship(node) && !ResearchStationNodes.isStationNode(node);
    }

    private Set<String> allocatedNodeIds() {
        return ShipSkillDataManager.get(memberId).getAllocatedNodeIds();
    }

    private ScreenRect notableBounds() {
        SkillNode notable = shownNotable != null ? shownNotable : nearestNotable();
        return notable == null ? null : screen.nodeBounds(notable);
    }

    private SkillNode nearestNotable() {
        Set<String> visited = new HashSet<>(allocatedNodeIds());
        Deque<String> queue = new ArrayDeque<>(visited);
        while (!queue.isEmpty()) {
            for (SkillNode neighbour : SkillTree.topology().drawnNeighbours(queue.poll())) {
                if (!visited.add(neighbour.getId()) || !isOpen(neighbour)) {
                    continue;
                }
                if (neighbour.getType().getTier() == SkillTier.NOTABLE && !session.isAllocated(neighbour)) {
                    return neighbour;
                }
                queue.add(neighbour.getId());
            }
        }
        return null;
    }

    private void showNotable() {
        shownNotable = nearestNotable();
        ScreenRect bounds = shownNotable == null ? null : screen.nodeBounds(shownNotable);
        pannedToNotable = bounds != null && !isOnScreen(bounds);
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

    private boolean isOnScreen(ScreenRect bounds) {
        PositionAPI canvas = screen.canvasPosition();
        return new ScreenRect(canvas.getX(), canvas.getY(), canvas.getWidth(), canvas.getHeight()).inflated(-ON_SCREEN_MARGIN)
                .contains(bounds.centreX(), bounds.centreY());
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
            clickableBounds.addAll(onScreenFrontierBounds());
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
