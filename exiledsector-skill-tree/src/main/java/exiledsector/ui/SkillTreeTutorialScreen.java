package exiledsector.ui;

import com.fs.starfarer.api.ui.PositionAPI;
import exiledsector.skills.SkillNode;

interface SkillTreeTutorialScreen {

    PositionAPI canvasPosition();

    CanvasMode mode();

    ScreenRect nodeBounds(SkillNode node);

    boolean choicePickerOptionAt(float x, float y);

    void panTo(SkillNode node);

    boolean hasHyperspaceMap();

    boolean showsVolume(String volume);

    void enterHyperspace();

    void returnFromHyperspace();

    boolean isOnHyperspaceMap();

    ScreenRect volumeBounds(String volume);
}
