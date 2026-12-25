package exiledsector.testkit.paper;

public enum PaperAim {
    SHIPS(false, false, true),
    FIGHTERS_FIRST(false, true, true),
    POINT_DEFENSE(true, true, true),
    POINT_DEFENSE_ANTI_FIGHTER(true, true, false),
    POINT_DEFENSE_ONLY(true, false, false);

    private final boolean missiles;
    private final boolean fighters;
    private final boolean ships;

    PaperAim(boolean missiles, boolean fighters, boolean ships) {
        this.missiles = missiles;
        this.fighters = fighters;
        this.ships = ships;
    }

    public boolean missiles() {
        return missiles;
    }

    public boolean fighters() {
        return fighters;
    }

    public boolean ships() {
        return ships;
    }

    public boolean pointDefense() {
        return missiles;
    }
}
