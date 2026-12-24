package exiledsector;

import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;

public final class SectorMemory {

    private SectorMemory() {
    }

    public static boolean flag(SectorAPI sector, String key) {
        MemoryAPI sectorMemory = sector == null ? null : sector.getMemoryWithoutUpdate();
        return sectorMemory != null && sectorMemory.getBoolean(key);
    }

    public static void raise(SectorAPI sector, String key) {
        MemoryAPI sectorMemory = sector == null ? null : sector.getMemoryWithoutUpdate();
        if (sectorMemory != null) {
            sectorMemory.set(key, true);
        }
    }
}
