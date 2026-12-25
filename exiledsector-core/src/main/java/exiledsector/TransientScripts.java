package exiledsector;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.campaign.SectorAPI;

import java.util.function.Supplier;

public final class TransientScripts {

    private TransientScripts() {
    }

    public static <S extends EveryFrameScript> S addIfMissing(SectorAPI sector, Class<S> scriptClass, Supplier<? extends S> script) {
        if (sector.hasTransientScript(scriptClass)) {
            return null;
        }
        S added = script.get();
        sector.addTransientScript(added);
        return added;
    }

    public static void nextFrame(SectorAPI sector, Runnable action) {
        sector.addTransientScript(new NextFrame(action));
    }

    private static final class NextFrame implements EveryFrameScript {

        private final Runnable action;
        private boolean done;

        private NextFrame(Runnable action) {
            this.action = action;
        }

        @Override
        public boolean isDone() {
            return done;
        }

        @Override
        public boolean runWhilePaused() {
            return true;
        }

        @Override
        public void advance(float amount) {
            if (done) {
                return;
            }
            done = true;
            action.run();
        }
    }
}
