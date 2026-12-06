package exiledsector.testkit;

import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ExtensionContext.Namespace;

public class StaticStateExtension implements BeforeAllCallback, AfterAllCallback, BeforeEachCallback, AfterEachCallback {

    private static final Namespace NAMESPACE = Namespace.create(StaticStateExtension.class);
    private static final String STATE_KEY = "state";

    @Override
    public void beforeAll(ExtensionContext context) {
        capture(context);
    }

    @Override
    public void afterAll(ExtensionContext context) {
        restore(context);
    }

    @Override
    public void beforeEach(ExtensionContext context) {
        capture(context);
    }

    @Override
    public void afterEach(ExtensionContext context) {
        restore(context);
    }

    private static void capture(ExtensionContext context) {
        context.getStore(NAMESPACE).put(STATE_KEY, StaticState.capture());
    }

    private static void restore(ExtensionContext context) {
        StaticState state = context.getStore(NAMESPACE).remove(STATE_KEY, StaticState.class);
        if (state != null) {
            state.restore();
        }
    }
}
