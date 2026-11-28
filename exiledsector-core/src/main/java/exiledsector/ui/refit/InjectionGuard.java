package exiledsector.ui.refit;

import org.apache.log4j.Logger;

public final class InjectionGuard {

    private final Logger logger;
    private final String failureMessage;
    private boolean failed;

    public InjectionGuard(Class<?> owner, String failureMessage) {
        this.logger = Logger.getLogger(owner);
        this.failureMessage = failureMessage;
    }

    public boolean failed() {
        return failed;
    }

    public void disable(Throwable e) {
        failed = true;
        logger.error(failureMessage, e);
    }

    public void reset() {
        failed = false;
    }
}
