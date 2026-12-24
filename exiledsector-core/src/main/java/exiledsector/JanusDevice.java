package exiledsector;

import com.fs.starfarer.api.campaign.SectorAPI;
import org.apache.log4j.Logger;

public final class JanusDevice {

    public static final String FLAG = "$playerCanUseGates";
    private static final Logger LOG = Logger.getLogger(JanusDevice.class);

    private JanusDevice() {
    }

    public static boolean obtained(SectorAPI sector) {
        try {
            return SectorMemory.flag(sector, FLAG);
        } catch (RuntimeException e) {
            LOG.error(ExiledSector.LOG_PREFIX + "Failed to check " + FLAG + "; treating the Janus Device as not obtained", e);
            return false;
        }
    }
}
