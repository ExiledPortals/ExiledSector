package exiledsector.testkit;

import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

public class KitMockRecordingExtension implements BeforeAllCallback, AfterAllCallback {

    private static final ExtensionContext.Namespace NAMESPACE = ExtensionContext.Namespace.create(KitMockRecordingExtension.class);
    private static final String PREVIOUS_KEY = "previous";

    @Override
    public void beforeAll(ExtensionContext context) {
        context.getStore(NAMESPACE).put(PREVIOUS_KEY, TestMocks.recording());
        TestMocks.recording(TestMocks.recording() || recordsKitMocks(context.getRequiredTestClass()));
    }

    @Override
    public void afterAll(ExtensionContext context) {
        Boolean previous = context.getStore(NAMESPACE).remove(PREVIOUS_KEY, Boolean.class);
        TestMocks.recording(Boolean.TRUE.equals(previous));
    }

    private static boolean recordsKitMocks(Class<?> testClass) {
        for (Class<?> type = testClass; type != null; type = type.getEnclosingClass()) {
            if (type.isAnnotationPresent(RecordedKitMocks.class)) {
                return true;
            }
        }
        return false;
    }
}
