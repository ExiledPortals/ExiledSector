package exiledsector.ui.refit;

final class UnlockedWeaponPickerMode {

    private static boolean unlockedChosen;

    private UnlockedWeaponPickerMode() {
    }

    static boolean unlockedChosen() {
        return unlockedChosen;
    }

    static void choose(boolean unlocked) {
        unlockedChosen = unlocked;
    }

    static void forget() {
        unlockedChosen = false;
    }
}
