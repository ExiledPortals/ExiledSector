package exiledsector.items.modifier;

public record ModifierFlags(boolean immutable, boolean overcharged, boolean warped, boolean grafted) {

    public static final ModifierFlags NONE = new ModifierFlags(false, false, false, false);

    public ModifierFlags(boolean immutable, boolean overcharged, boolean warped) {
        this(immutable, overcharged, warped, false);
    }

    public ModifierFlags asImmutable() {
        return new ModifierFlags(true, overcharged, warped, grafted);
    }

    public ModifierFlags asOvercharged() {
        return new ModifierFlags(immutable, true, warped, grafted);
    }

    public ModifierFlags withoutOvercharge() {
        return new ModifierFlags(immutable, false, warped, grafted);
    }

    public ModifierFlags asWarped() {
        return new ModifierFlags(immutable, overcharged, true, grafted);
    }

    public ModifierFlags asGrafted() {
        return new ModifierFlags(immutable, overcharged, warped, true);
    }
}
