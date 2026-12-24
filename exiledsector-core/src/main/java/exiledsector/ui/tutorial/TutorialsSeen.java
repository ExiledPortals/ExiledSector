package exiledsector.ui.tutorial;

import exiledsector.ExiledSector;
import exiledsector.ModSettings;
import lunalib.lunaUtil.LunaCommons;
import org.apache.log4j.Logger;

import java.util.function.BooleanSupplier;

public final class TutorialsSeen {

    public static final String SHOW_FIELD_ID = "exiledSector_showTutorials";
    public static final boolean DEFAULT_SHOW = true;

    public interface Store {

        int seenVersion(String tutorialId);

        void markSeen(String tutorialId, int version);
    }

    private static final TutorialsSeen STANDARD = new TutorialsSeen(new LunaCommonsStore(),
            () -> ModSettings.booleanOr(SHOW_FIELD_ID, DEFAULT_SHOW));

    private final Store store;
    private final BooleanSupplier tutorialsShown;

    public TutorialsSeen(Store store, BooleanSupplier tutorialsShown) {
        this.store = store;
        this.tutorialsShown = tutorialsShown;
    }

    public static TutorialsSeen standard() {
        return STANDARD;
    }

    public boolean shouldShow(Tutorial tutorial) {
        return tutorialsShown.getAsBoolean() && store.seenVersion(tutorial.id()) < tutorial.version();
    }

    public void markSeen(Tutorial tutorial) {
        store.markSeen(tutorial.id(), tutorial.version());
    }

    private static final class LunaCommonsStore implements Store {

        private static final Logger LOG = Logger.getLogger(TutorialsSeen.class);
        private static final String KEY_PREFIX = "tutorial.";

        @Override
        public int seenVersion(String tutorialId) {
            try {
                return LunaCommons.get(ExiledSector.MOD_ID, KEY_PREFIX + tutorialId) instanceof Number version ? version.intValue() : 0;
            } catch (Exception e) {
                LOG.warn(ExiledSector.LOG_PREFIX + "Could not read the seen state of tutorial " + tutorialId, e);
                return Integer.MAX_VALUE;
            }
        }

        @Override
        public void markSeen(String tutorialId, int version) {
            try {
                LunaCommons.set(ExiledSector.MOD_ID, KEY_PREFIX + tutorialId, version);
            } catch (Exception e) {
                LOG.warn(ExiledSector.LOG_PREFIX + "Could not save the seen state of tutorial " + tutorialId, e);
            }
        }
    }
}
