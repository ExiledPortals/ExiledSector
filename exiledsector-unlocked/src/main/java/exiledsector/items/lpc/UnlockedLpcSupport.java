package exiledsector.items.lpc;

import exiledsector.items.unlocked.UnlockedItemSupport;

public final class UnlockedLpcSupport extends UnlockedItemSupport {

    public static final String SAVE_ALIAS = "exiledSector.UnlockedLpc";
    public static final UnlockedLpcSupport INSTANCE = new UnlockedLpcSupport();

    private UnlockedLpcSupport() {
        super(new Shape(UnlockedLpcCatalogue.INSTANCE, UnlockedLpc.class, SAVE_ALIAS, UnlockedLpc::new, UnlockedLpc::new, UnlockedLpcSpecs::available,
                "unlockedLpc"));
    }
}
