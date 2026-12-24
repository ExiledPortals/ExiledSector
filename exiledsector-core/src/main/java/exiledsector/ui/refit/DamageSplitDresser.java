package exiledsector.ui.refit;

import exiledsector.ExiledSector;

final class DamageSplitDresser implements TooltipDresser {

    static final TooltipDresser INSTANCE = new DamageSplitDresser();
    static final InjectionGuard GUARD = new InjectionGuard(DamageSplitDresser.class,
            ExiledSector.LOG_PREFIX + "Weapon tooltips show damage without the split from damage conversions until the game restarts");

    private DamageSplitDresser() {
    }

    @Override
    public InjectionGuard guard() {
        return GUARD;
    }

    @Override
    public TooltipDresser.Dressing attachTo(Object shownTooltip, Class<?> tooltipClass) throws Throwable {
        return DamageSplitLayout.attachTo(shownTooltip, tooltipClass);
    }
}
