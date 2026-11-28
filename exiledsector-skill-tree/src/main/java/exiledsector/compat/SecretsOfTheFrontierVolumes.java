package exiledsector.compat;

public final class SecretsOfTheFrontierVolumes {

    // TODO: delete this flag and every check on it once Inventor Raccoon approves the Melodic and Dustkeeper volumes
    public static final boolean HIDDEN_UNTIL_PERMISSION = true;

    private SecretsOfTheFrontierVolumes() {
    }

    public static boolean isModEnabled() {
        return !HIDDEN_UNTIL_PERMISSION && SecretsOfTheFrontierCompat.TARGET.isEnabled();
    }
}
