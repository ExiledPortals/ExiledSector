package exiledsector.ui.refit;

final class UnlockedPickerMode {

    private static boolean unlockedChosen;

    private UnlockedPickerMode() {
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
