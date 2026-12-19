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
    private SkillNode shownSocket;

    SocketTutorial(String memberId, SkillTreeTutorialScreen screen, TreeAllocationSession session, SkillTreeChrome chrome) {
        this.screen = screen;
        this.nodes = new TutorialTreeNodes(memberId, screen, session);
        this.chrome = chrome;
    }

    Tutorial build() {
        return new Tutorial(ID, VERSION, List.of(
                step("socketItems", () -> chrome.socketItemsBounds(screen.mode())),
                step("sockets", this::socketBounds).onEntering(this::showSocket).onLeaving(() -> shownSocket = null),
                step("hullItems", () -> chrome.socketItemsBounds(screen.mode())),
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

    private ScreenRect socketBounds() {
        SkillNode socket = shownSocket != null ? shownSocket : nearestSocket();
        return socket == null ? null : screen.nodeBounds(socket);
    }

    private SkillNode nearestSocket() {
        return nodes.nearest(node -> node.getType().getTier() == SkillTier.SOCKET);
    }

    private void showSocket() {
        shownSocket = nearestSocket();
        ScreenRect bounds = shownSocket == null ? null : screen.nodeBounds(shownSocket);
        if (bounds != null && !nodes.isOnScreen(bounds)) {
            screen.panTo(shownSocket);
        }
    }

    private ScreenRect volumeBounds(String volume) {
        if (screen.isOnHyperspaceMap()) {
            return screen.volumeBounds(volume);
        }
        return screen.hasHyperspaceMap() && screen.showsVolume(volume) ? ScreenRect.NONE : null;
    }
}
