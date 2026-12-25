package exiledsector;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.campaign.SectorAPI;

import java.util.function.Supplier;

public final class TransientScripts {

    private TransientScripts() {
    }

    public static void addIfMissing(SectorAPI sector, Class<? extends EveryFrameScript> scriptClass, Supplier<? extends EveryFrameScript> script) {
        if (!sector.hasTransientScript(scriptClass)) {
            sector.addTransientScript(script.get());
        }
    }
}
