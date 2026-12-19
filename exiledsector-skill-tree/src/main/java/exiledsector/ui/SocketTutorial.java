package exiledsector.ui;

import exiledsector.i18n.Translation;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.tags.SkillTags;
import exiledsector.ui.node.TreeAllocationSession;
import exiledsector.ui.tutorial.Tutorial;
import exiledsector.ui.tutorial.TutorialFocus;
import exiledsector.ui.tutorial.TutorialStep;

import java.util.List;

final class SocketTutorial {

    static final String ID = "sockets";
    static final int VERSION = 2;
    static final String EXAMPLE_VOLUME = "hegemony";
    private static final String KEY_PREFIX = "ui.tutorial.sockets.";

    private final SkillTreeTutorialScreen screen;
    private final TutorialTreeNodes nodes;
    private final SkillTreeChrome chrome;
    private SkillNode shownNode;

    SocketTutorial(String memberId, SkillTreeTutorialScreen screen, TreeAllocationSession session, SkillTreeChrome chrome) {
        this.screen = screen;
        this.nodes = new TutorialTreeNodes(memberId, screen, session);
        this.chrome = chrome;
    }

    Tutorial build() {
        return new Tutorial(ID, VERSION, List.of(
                step("socketItems", () -> chrome.socketItemsBounds(screen.mode())),
                nodeStep("sockets", SkillTier.SOCKET),
                step("hullItems", () -> chrome.socketItemsBounds(screen.mode())),
                nodeStep("stableLocations", SkillTier.STABLE_LOCATION),
                step("hyperspace", () -> volumeBounds(SkillTags.CORE_VOLUME)).onEntering(screen::enterHyperspace),
                step("volumes", () -> volumeBounds(EXAMPLE_VOLUME))));
    }

    void ended() {
        screen.returnFromHyperspace();
    }

    private static TutorialStep step(String name, TutorialFocus focus) {
        return TutorialStep.of(() -> Translation.text(KEY_PREFIX + name + ".title"),
                () -> List.of(Translation.styled(KEY_PREFIX + name + ".body")), focus);
    }

    private TutorialStep nodeStep(String name, SkillTier tier) {
        return step(name, () -> nodeBounds(tier)).onEntering(() -> showNearest(tier)).onLeaving(() -> shownNode = null);
    }

    private ScreenRect nodeBounds(SkillTier tier) {
        SkillNode node = shownNode != null ? shownNode : nearest(tier);
        return node == null ? null : screen.nodeBounds(node);
    }

    private SkillNode nearest(SkillTier tier) {
        return nodes.nearest(node -> node.getType().getTier() == tier);
    }

    private void showNearest(SkillTier tier) {
        shownNode = nearest(tier);
        ScreenRect bounds = shownNode == null ? null : screen.nodeBounds(shownNode);
        if (bounds != null && !nodes.isOnScreen(bounds)) {
            screen.panTo(shownNode);
        }
    }

    private ScreenRect volumeBounds(String volume) {
        if (screen.isOnHyperspaceMap()) {
            return screen.volumeBounds(volume);
        }
        return screen.hasHyperspaceMap() && screen.showsVolume(volume) ? ScreenRect.NONE : null;
    }
}
