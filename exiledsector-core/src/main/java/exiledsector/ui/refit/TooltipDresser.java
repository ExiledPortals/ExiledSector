package exiledsector.ui.refit;

public interface TooltipDresser {

    interface Dressing {

        Object tooltip();

        void keepShown(Object screenPanel) throws Throwable;

        default boolean scrollsOn(float screenHeight) {
            return false;
        }

        default void scrollBy(float wheelNotches) {
        }
    }

    InjectionGuard guard();

    Dressing attachTo(Object shownTooltip, Class<?> tooltipClass) throws Throwable;
}
