package exiledsector.compat;

import com.fs.starfarer.api.Global;
import org.apache.log4j.Level;
import org.apache.log4j.Logger;

import java.lang.invoke.MethodHandle;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

public final class OptionalApi {

    public enum RuntimeFailure {
        RETRY_NEXT_CALL, DISABLE
    }

    public interface Call<T> {
        T invoke(OptionalApi api) throws Throwable;
    }

    public record Feature(OptionalApi api, String description) {
    }

    private static final List<OptionalApi> EVERY_API = new CopyOnWriteArrayList<>();

    private final List<ApiMember> members;
    private final Logger log;
    private final Level failureLevel;
    private final String failureMessage;
    private final RuntimeFailure runtimeFailure;
    private Map<ApiMember, MethodHandle> handles;
    private boolean unavailable;
    private boolean runtimeFailureLogged;

    public OptionalApi(List<ApiMember> members, Logger log, Level failureLevel, String failureMessage, RuntimeFailure runtimeFailure) {
        this.members = List.copyOf(members);
        this.log = log;
        this.failureLevel = failureLevel;
        this.failureMessage = failureMessage;
        this.runtimeFailure = runtimeFailure;
        EVERY_API.add(this);
    }

    public static void resetAll() {
        EVERY_API.forEach(OptionalApi::reset);
    }

    // java:S1181: MethodHandle.invoke declares Throwable, and nothing an choice mod throws may reach the game
    @SuppressWarnings("java:S1181")
    public <T> T call(Call<T> call, T fallback) {
        if (unavailable) {
            return fallback;
        }
        try {
            resolve();
            return call.invoke(this);
        } catch (ReflectiveOperationException | LinkageError e) {
            unavailable = true;
            log.log(failureLevel, failureMessage, e);
            return fallback;
        } catch (Throwable e) {
            if (runtimeFailure == RuntimeFailure.DISABLE) {
                unavailable = true;
                log.log(failureLevel, failureMessage, e);
            } else if (!runtimeFailureLogged) {
                runtimeFailureLogged = true;
                log.log(failureLevel, failureMessage, e);
            }
            return fallback;
        }
    }

    public MethodHandle handle(ApiMember member) {
        return handles.get(member);
    }

    public List<ApiMember> missingMembers() {
        return ApiMember.missingFrom(members, Global.getSettings().getScriptClassLoader());
    }

    public static List<String> missingFeatures(Feature... features) {
        List<String> missing = new ArrayList<>();
        for (Feature feature : features) {
            if (!feature.api().missingMembers().isEmpty()) {
                missing.add(feature.description());
            }
        }
        return missing;
    }

    public void reset() {
        handles = null;
        unavailable = false;
        runtimeFailureLogged = false;
    }

    private void resolve() throws ReflectiveOperationException {
        if (handles != null) {
            return;
        }
        ClassLoader loader = Global.getSettings().getScriptClassLoader();
        Map<ApiMember, MethodHandle> resolved = new IdentityHashMap<>();
        for (ApiMember member : members) {
            resolved.put(member, member.resolve(loader));
        }
        handles = resolved;
    }
}
