package exiledsector.items.weapon;

import exiledsector.items.unlocked.UnlockedItemSupport;

public final class UnlockedWeaponSupport extends UnlockedItemSupport {

    public static final String SAVE_ALIAS = "exiledSector.UnlockedWeapon";
    public static final UnlockedWeaponSupport INSTANCE = new UnlockedWeaponSupport();

    private UnlockedWeaponSupport() {
        super(new Shape(UnlockedWeaponCatalogue.INSTANCE, UnlockedWeapon.class, SAVE_ALIAS, UnlockedWeapon::new, UnlockedWeapon::new,
                UnlockedWeaponSpecs::available, "unlockedWeapon"));
    }
}
