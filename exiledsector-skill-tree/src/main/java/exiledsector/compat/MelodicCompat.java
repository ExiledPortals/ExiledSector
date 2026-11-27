package exiledsector.compat;

public final class MelodicCompat {

    // TODO: delete this flag and every check on it once Inventor Raccoon approves the Melodic volume
    public static final boolean HIDDEN_UNTIL_PERMISSION = true;

    private MelodicCompat() {
    }

    public static boolean isModEnabled() {
        return !HIDDEN_UNTIL_PERMISSION && SecretsOfTheFrontierCompat.TARGET.isEnabled();
    }
}
