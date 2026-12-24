package exiledsector.ui.refit;

import exiledsector.ExiledSector;

public final class UnlockedTooltipDresser implements TooltipDresser {

    static final InjectionGuard GUARD = new InjectionGuard(UnlockedTooltipDresser.class,
            ExiledSector.LOG_PREFIX + "DRM-unlocked weapon and LPC tooltips show without their modifier section and rarity border until the game restarts");

    private VanillaTooltipBorder border;

    @Override
    public InjectionGuard guard() {
        return GUARD;
    }

    @Override
    public TooltipDresser.Dressing attachTo(Object shownTooltip, Class<?> tooltipClass) throws Throwable {
        if (border == null) {
            border = VanillaTooltipBorder.resolve();
        }
        return UnlockedTooltipDressing.attachTo(shownTooltip, tooltipClass, border);
    }
}
