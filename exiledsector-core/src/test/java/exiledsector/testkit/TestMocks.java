package exiledsector.testkit;

import org.mockito.MockSettings;
import org.mockito.Mockito;
import org.mockito.stubbing.Answer;

public final class TestMocks {

    private static final ThreadLocal<Boolean> RECORDING = ThreadLocal.withInitial(() -> false);

    private TestMocks() {
    }

    public static MockSettings settings() {
        return RECORDING.get() ? Mockito.withSettings() : Mockito.withSettings().stubOnly();
    }

    public static <T> T mock(Class<T> type) {
        return Mockito.mock(type, settings());
    }

    public static <T> T mock(Class<T> type, Answer<?> defaultAnswer) {
        return Mockito.mock(type, settings().defaultAnswer(defaultAnswer));
    }

    static boolean recording() {
        return RECORDING.get();
    }

    static void recording(boolean recording) {
        RECORDING.set(recording);
    }
}
