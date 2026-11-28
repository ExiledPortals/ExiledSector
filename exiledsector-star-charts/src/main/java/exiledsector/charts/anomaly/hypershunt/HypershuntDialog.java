package exiledsector.charts.anomaly.hypershunt;

import exiledsector.i18n.Translation;
import exiledsector.charts.anomaly.GuardedSiteDialog;
import exiledsector.ui.VanillaText;

public class HypershuntDialog extends GuardedSiteDialog {

    public HypershuntDialog() {
        super(CoronalHypershunt.STATION);
    }

    @Override
    protected void showSite() {
        options().clearOptions();
        VanillaText.plainPara(text(), Translation.gameText("chart.anomaly.coronal_hypershunt.beyondRepair"));
        addLeaveOption();
    }
}
