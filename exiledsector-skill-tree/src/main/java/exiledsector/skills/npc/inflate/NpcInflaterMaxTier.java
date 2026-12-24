package exiledsector.skills.npc.inflate;

import exiledsector.ExiledSector;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import org.apache.log4j.Logger;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;

final class NpcInflaterMaxTier {

    static final String FIELD_NAME = "maxTier";
    private static final Logger LOG = Logger.getLogger(NpcInflaterMaxTier.class);
    private static final MethodHandle GETTER = getter();

    private NpcInflaterMaxTier() {
    }

    static Integer of(DefaultFleetInflaterParams params) {
        if (params == null || GETTER == null) {
            return null;
        }
        try {
            return (Integer) GETTER.invoke(params);
        } catch (Throwable e) {
            LOG.warn(ExiledSector.LOG_PREFIX + "Could not read the inflater's max tier for splashes", e);
            return null;
        }
    }

    private static MethodHandle getter() {
        try {
            return MethodHandles.publicLookup().findGetter(DefaultFleetInflaterParams.class, FIELD_NAME, Integer.class);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }
}
