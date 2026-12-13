package variants_lib.scripts;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetInflater;

public class VariantsLibFleetInflater implements FleetInflater {

    @Override
    public void inflate(CampaignFleetAPI fleet) {
    }

    @Override
    public boolean removeAfterInflating() {
        return false;
    }

    @Override
    public void setRemoveAfterInflating(boolean removeAfterInflating) {
    }

    @Override
    public Object getParams() {
        return null;
    }

    @Override
    public float getQuality() {
        return 0f;
    }

    @Override
    public void setQuality(float quality) {
    }

    @Override
    public int getAverageNumSMods() {
        return 0;
    }
}
