package exiledsector.persistence;

import exiledsector.ExiledSector;
import com.fs.starfarer.api.campaign.SectorAPI;
import org.apache.log4j.Logger;

import java.util.Map;

public final class OneTimeLoadPass {

    private static final Logger LOG = Logger.getLogger(OneTimeLoadPass.class);

    private OneTimeLoadPass() {
    }

    public static void runOnce(SectorAPI sector, String doneKey, String passName, Runnable pass) {
        Map<String, Object> persistentData = sector == null ? null : sector.getPersistentData();
        if (persistentData == null || Boolean.TRUE.equals(persistentData.get(doneKey))) {
            return;
        }
        try {
            pass.run();
        } catch (RuntimeException e) {
            LOG.error(ExiledSector.LOG_PREFIX + "One-time load pass " + passName + " failed", e);
        }
        persistentData.put(doneKey, Boolean.TRUE);
    }
}
