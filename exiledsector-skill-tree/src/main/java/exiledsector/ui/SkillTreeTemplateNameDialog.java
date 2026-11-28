package exiledsector.ui;

import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import exiledsector.i18n.Translation;
import exiledsector.skills.template.SkillTreeTemplate;
import exiledsector.skills.template.TemplateNames;
import exiledsector.ui.util.BorderedPanel;
import exiledsector.ui.util.TextLabel;

import java.awt.Color;
import java.util.Collection;
import java.util.List;

final class SkillTreeTemplateNameDialog {

    private static final float WIDTH = 520f;
    private static final float HEIGHT = 236f;
    private static final float PADDING = ModalDialogFrame.PADDING;
    private static final float FIELD_HEIGHT = 40f;
    private static final float FIELD_TEXT_PADDING = 18f;
    private static final Color PROBLEM_COLOR = SkillTreePanelStyle.NEGATIVE_STAT_COLOR;

    private final ModalDialogFrame dialogFrame = new ModalDialogFrame();
    private final SkillTreeTextField nameField = new SkillTreeTextField(TemplateNames.MAX_LENGTH,
            UiFonts.DIALOG_TEXT, SkillTreePanelStyle.TOOLTIP_BODY_COLOR);
    private final SkillTreeUiButton saveButton = new SkillTreeUiButton(Translation.text("ui.template.dialog.save"));
    private final SkillTreeUiButton cancelButton = new SkillTreeUiButton(Translation.text("ui.template.dialog.cancel"));
    private final TextLabel titleLine = new TextLabel(UiFonts.TITLE, SkillTreePanelStyle.TOOLTIP_TITLE_COLOR);
    private final TextLabel summaryLine = new TextLabel(UiFonts.DIALOG_TEXT, SkillTreePanelStyle.TOOLTIP_BODY_COLOR);
    private final TextLabel problemLine = new TextLabel(UiFonts.DIALOG_TEXT, PROBLEM_COLOR)
            .set(Translation.text("ui.template.dialog.duplicate"));

    private String rootNodeId;
    private Collection<SkillTreeTemplate> existingTemplates = List.of();
    private TemplateNames.Problem nameProblem = TemplateNames.Problem.EMPTY;
    private String renamedTemplateId;

    void open(String rootNodeId, int nodeCount, Collection<SkillTreeTemplate> existingTemplates) {
        open(rootNodeId, nodeCount, existingTemplates, null);
    }

    void openRename(SkillTreeTemplate renamedTemplate, Collection<SkillTreeTemplate> existingTemplates) {
        open(renamedTemplate.rootNodeId(), 0, existingTemplates, renamedTemplate);
    }

    private void open(String rootNodeId, int nodeCount, Collection<SkillTreeTemplate> existingTemplates, SkillTreeTemplate renamedTemplate) {
        this.rootNodeId = rootNodeId;
        this.existingTemplates = existingTemplates;
        this.renamedTemplateId = renamedTemplate == null ? null : renamedTemplate.id();
        dialogFrame.open();
        hideButtons();
        titleLine.set(Translation.text(renamedTemplate == null ? "ui.template.dialog.title" : "ui.template.dialog.renameTitle"));
        nameField.setText(renamedTemplate == null ? "" : renamedTemplate.name());
        nameField.focus(true);
        revalidate();
        summaryLine.set(renamedTemplate == null ? Translation.msg("ui.template.dialog.summary").count(nodeCount).text()
                : Translation.text("ui.template.dialog.renameSummary"));
        saveButton.setLabel(Translation.text(renamedTemplate == null ? "ui.template.dialog.save" : "ui.template.dialog.rename"));
    }

    void close() {
        dialogFrame.close();
        hideButtons();
        nameField.focus(false);
    }

    String renamedTemplateId() {
        return renamedTemplateId;
    }

    boolean isOpen() {
        return dialogFrame.isOpen();
    }

    boolean isBlocking() {
        return dialogFrame.isBlocking();
    }

    String name() {
        return TemplateNames.normalise(nameField.text());
    }

    boolean canSave() {
        return nameProblem == TemplateNames.Problem.NONE;
    }

    SkillTreeTextField.KeyResult handleKey(InputEventAPI event) {
        SkillTreeTextField.KeyResult result = nameField.handleKey(event);
        if (result == SkillTreeTextField.KeyResult.EDITED) {
            revalidate();
        }
        return result;
    }

    TemplateAction actionAt(float x, float y) {
        if (saveButton.isClickable(x, y)) {
            return TemplateAction.of(TemplateAction.Kind.DIALOG_SAVE);
        }
        if (cancelButton.isClickable(x, y)) {
            return TemplateAction.of(TemplateAction.Kind.DIALOG_CANCEL);
        }
        return TemplateAction.NONE;
    }

    void advance(float amount) {
        dialogFrame.advance(amount);
        if (dialogFrame.isOpen()) {
            nameField.advance(amount);
        }
    }

    void render(PositionAPI canvasPosition, float mouseX, float mouseY, float alphaMult) {
        dialogFrame.render(canvasPosition, WIDTH, HEIGHT, SkillTreePanelStyle.GLOW_COLOR, alphaMult,
                (frameLeft, frameBottom, frameWidth, frameHeight, frameAlpha) -> renderContent(frameLeft, frameBottom, mouseX, mouseY, frameAlpha));
    }

    private void renderContent(float dialogLeft, float dialogBottom, float mouseX, float mouseY, float alphaMult) {
        float cursorTop = dialogBottom + HEIGHT - PADDING;
        titleLine.setAlpha(alphaMult).draw(dialogLeft + PADDING, cursorTop);
        cursorTop -= UiFonts.TITLE.size() + 8f;
        summaryLine.setAlpha(alphaMult).draw(dialogLeft + PADDING, cursorTop);
        cursorTop -= UiFonts.DIALOG_TEXT.size() + 12f;
        float fieldBottom = cursorTop - FIELD_HEIGHT;
        BorderedPanel.draw(dialogLeft + PADDING, fieldBottom, WIDTH - PADDING * 2f, FIELD_HEIGHT, alphaMult);
        nameField.render(dialogLeft + PADDING + FIELD_TEXT_PADDING, fieldBottom, WIDTH - (PADDING + FIELD_TEXT_PADDING) * 2f, FIELD_HEIGHT, "", alphaMult);
        if (nameProblem == TemplateNames.Problem.DUPLICATE) {
            problemLine.setAlpha(alphaMult).draw(dialogLeft + PADDING, fieldBottom - 6f);
        }

        ModalDialogFrame.placeButtonPair(saveButton, cancelButton, dialogLeft, dialogBottom, WIDTH);
        saveButton.setEnabled(canSave());
        saveButton.render(mouseX, mouseY, alphaMult);
        cancelButton.render(mouseX, mouseY, alphaMult);
    }

    private void hideButtons() {
        saveButton.hide();
        cancelButton.hide();
    }

    private void revalidate() {
        nameProblem = TemplateNames.validate(nameField.text(), rootNodeId, existingTemplates, renamedTemplateId);
    }
}
