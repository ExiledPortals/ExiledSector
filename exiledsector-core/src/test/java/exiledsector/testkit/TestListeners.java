package exiledsector.testkit;

import com.fs.starfarer.api.combat.listeners.CombatListenerManagerAPI;
import org.mockito.invocation.InvocationOnMock;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.withSettings;

final class TestListeners {

    private final List<Object> listeners = new ArrayList<>();
    private final CombatListenerManagerAPI manager = mock(CombatListenerManagerAPI.class, withSettings().defaultAnswer(this::answer));

    CombatListenerManagerAPI manager() {
        return manager;
    }

    boolean handles(String methodName) {
        return switch (methodName) {
            case "addListener", "removeListener", "removeListenerOfClass", "hasListener", "hasListenerOfClass", "getListeners" -> true;
            default -> false;
        };
    }

    Object answer(InvocationOnMock invocation) throws Throwable {
        Object argument = invocation.getArguments().length == 0 ? null : invocation.getArgument(0);
        switch (invocation.getMethod().getName()) {
            case "addListener":
                listeners.add(argument);
                return null;
            case "removeListener":
                listeners.remove(argument);
                return null;
            case "removeListenerOfClass":
                listeners.removeIf(listener -> isOfClass(listener, argument));
                return null;
            case "hasListener":
                return listeners.contains(argument);
            case "hasListenerOfClass":
                return listeners.stream().anyMatch(listener -> isOfClass(listener, argument));
            case "getListeners":
                return listeners.stream().filter(listener -> isOfClass(listener, argument)).collect(Collectors.toCollection(ArrayList::new));
            default:
                return RETURNS_DEFAULTS.answer(invocation);
        }
    }

    private static boolean isOfClass(Object listener, Object listenerClass) {
        return listenerClass instanceof Class<?> type && type.isInstance(listener);
    }
}
