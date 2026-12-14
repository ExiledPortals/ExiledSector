package exiledsector.charts.anomaly.habitat;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.OptionPanelAPI;
import com.fs.starfarer.api.campaign.VisualPanelAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.characters.SkillSpecAPI;
import com.fs.starfarer.api.impl.campaign.rulecmd.AddRemoveCommodity;
import com.fs.starfarer.api.util.Misc;
import exiledsector.PlayerFleet;
import exiledsector.charts.anomaly.AnomalyDialog;
import exiledsector.charts.anomaly.AnomalyRun;
import exiledsector.charts.anomaly.AnomalyState;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Style;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.officers.SleeperOfficers;
import exiledsector.ui.VanillaText;

import java.util.List;

public class SleeperHabitatDialog extends AnomalyDialog {

    static final String PREFIX = "chart.anomaly.sleeper_habitat.";

    record WakeOption(int pod) {
    }

    private final AnomalyRun run;

    SleeperHabitatDialog(AnomalyRun run) {
        this.run = run;
    }

    private AnomalyState state() {
        return run.state(SleeperHabitat.ANOMALY_ID);
    }

    @Override
    protected void open() {
        showEntityVisual(dialog().getInteractionTarget());
        List<Long> seeds = SleeperPods.seeds(state());
        if (seeds.isEmpty()) {
            VanillaText.plainPara(text(), Translation.gameText(PREFIX + "stale"));
        } else if (SleeperPods.woken(state()) >= 0) {
            VanillaText.plainPara(text(), Translation.gameText(PREFIX + "dark"));
        } else {
            VanillaText.plainPara(text(), Translation.gameText(PREFIX + "description"));
            showSleepers(seeds);
        }
        showOptions();
    }

    private void showSleepers(List<Long> seeds) {
        VanillaText.plainPara(text(), Translation.gameText(PREFIX + "records"));
        VisualPanelAPI visual = dialog().getVisualPanel();
        for (int pod = 0; pod < seeds.size(); pod++) {
            long seed = seeds.get(pod);
            PersonAPI sleeper = SleeperOfficers.create(seed);
            if (pod == 0) {
                visual.showPersonInfo(sleeper, true, false);
            } else if (pod == 1) {
                visual.showSecondPerson(sleeper);
            } else if (pod == 2) {
                visual.showThirdPerson(sleeper);
            }
            VanillaText.addPara(text(), I18n.forGameText(() -> Translation.msg(PREFIX + "record")
                    .arg("name", StyledText.styled(sleeper.getNameString(), Style.HIGHLIGHT))
                    .arg("skill", StyledText.styled(skillName(SleeperOfficers.startingSkill(seed)), Style.HIGHLIGHT)).styled()), Misc.getTextColor());
            text().addSkillPanel(sleeper, false);
        }
    }

    private void showOptions() {
        OptionPanelAPI options = options();
        options.clearOptions();
        if (SleeperPods.woken(state()) < 0) {
            List<Long> seeds = SleeperPods.seeds(state());
            for (int pod = 0; pod < seeds.size(); pod++) {
                String name = SleeperOfficers.create(seeds.get(pod)).getNameString();
                options.addOption(I18n.forGameText(() -> Translation.msg(PREFIX + "option.wake").arg("name", name).text()), new WakeOption(pod));
            }
        }
        addLeaveOption();
    }

    private static String skillName(String skillId) {
        SkillSpecAPI spec = skillId == null ? null : Global.getSettings().getSkillSpec(skillId);
        return spec == null ? String.valueOf(skillId) : spec.getName();
    }

    private void wake(int pod) {
        CampaignFleetAPI fleet = PlayerFleet.orNull();
        List<Long> seeds = SleeperPods.seeds(state());
        if (fleet == null || pod >= seeds.size() || !SleeperPods.wake(state(), pod)) {
            showOptions();
            return;
        }
        PersonAPI sleeper = SleeperOfficers.create(seeds.get(pod));
        fleet.getFleetData().addOfficer(sleeper);
        VisualPanelAPI visual = dialog().getVisualPanel();
        visual.hideSecondPerson();
        visual.hideThirdPerson();
        visual.showPersonInfo(sleeper, true, false);
        VanillaText.plainPara(text(), I18n.forGameText(() -> Translation.msg(PREFIX + "woken").arg("name", sleeper.getNameString()).text()));
        AddRemoveCommodity.addOfficerGainText(sleeper, text());
        showOptions();
    }

    @Override
    public void optionSelected(String optionText, Object optionData) {
        dialog().addOptionSelectedText(optionData);
        if (optionData instanceof WakeOption option) {
            wake(option.pod());
        } else {
            dialog().dismiss();
        }
    }
}
