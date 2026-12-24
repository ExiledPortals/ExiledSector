package exiledsector.skills.skilleffect;

import exiledsector.ExiledSector;
import org.apache.log4j.Logger;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.HashMap;
import java.util.Map;

public final class PublicMethodHandles {

    private static final Logger LOG = Logger.getLogger(PublicMethodHandles.class);

    private final String methodName;
    private final MethodType methodType;
    private final Map<Class<?>, MethodHandle> handlesByOwner = new HashMap<>();

    public PublicMethodHandles(String methodName, MethodType methodType) {
        this.methodName = methodName;
        this.methodType = methodType;
    }

    public MethodHandle find(Class<?> owner) {
        if (handlesByOwner.containsKey(owner)) {
            return handlesByOwner.get(owner);
        }
        MethodHandle found = resolve(owner);
        handlesByOwner.put(owner, found);
        return found;
    }

    private MethodHandle resolve(Class<?> owner) {
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        for (Class<?> candidate = owner; candidate != null; candidate = candidate.getSuperclass()) {
            try {
                return lookup.findVirtual(candidate, methodName, methodType);
            } catch (ReflectiveOperationException | LinkageError | SecurityException e) {
                LOG.debug(ExiledSector.LOG_PREFIX + "No reachable " + methodName + "() on " + candidate.getName(), e);
            }
        }
        return null;
    }
}
