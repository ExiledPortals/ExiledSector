package exiledsector.ui;

import exiledsector.ui.socket.SocketPanelTab;

interface HullItemsTutorialScreen {

    ScreenRect upgradesBounds();

    ScreenRect shipBounds();

    ScreenRect storageBounds();

    ScreenRect craftingBenchButtonBounds();

    ScreenRect patternsBounds();

    void showTab(SocketPanelTab tab);
}
