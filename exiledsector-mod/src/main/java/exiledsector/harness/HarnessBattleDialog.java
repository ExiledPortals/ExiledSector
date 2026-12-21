package exiledsector.harness;

import com.fs.starfarer.api.combat.BattleCreationContext;
import com.fs.starfarer.api.combat.EngagementResultAPI;
import exiledsector.ui.BaseDialogPlugin;

final class HarnessBattleDialog extends BaseDialogPlugin {

    private final HarnessBattle harnessBattle;
    private boolean battleStarted;

    HarnessBattleDialog(HarnessBattle harnessBattle) {
        this.harnessBattle = harnessBattle;
    }

    @Override
    protected void open() {
    }

    boolean startBattle(BattleCreationContext context) {
        if (dialog() == null || battleStarted) {
            return false;
        }
        battleStarted = true;
        dialog().startBattle(context);
        return true;
    }

    boolean battleStarted() {
        return battleStarted;
    }

    @Override
    public void optionSelected(String optionText, Object optionData) {
    }

    @Override
    public void backFromEngagement(EngagementResultAPI battleResult) {
        harnessBattle.finishFromDialog();
        dialog().dismiss();
    }
}
