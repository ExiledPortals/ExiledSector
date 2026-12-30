package exiledsector.ui.atlas;

import exiledsector.CurrentDialog;
import exiledsector.ui.BaseDialogPlugin;

public final class AtlasAbilityDialog extends BaseDialogPlugin {

    private boolean opened;
    private boolean dismissed;

    @Override
    protected void open() {
        options().clearOptions();
    }

    @Override
    public void advance(float amount) {
        if (opened || dismissed) {
            return;
        }
        opened = AtlasScreen.openIn(dialog(), this::dismiss);
        if (!opened) {
            dismiss();
        }
    }

    private void dismiss() {
        if (dismissed || dialog() == null) {
            return;
        }
        dismissed = true;
        if (CurrentDialog.orNull() == dialog()) {
            dialog().dismiss();
        }
    }

    @Override
    public void optionSelected(String optionText, Object optionData) {
    }
}
