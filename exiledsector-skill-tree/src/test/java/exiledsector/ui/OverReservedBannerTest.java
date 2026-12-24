package exiledsector.ui;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class OverReservedBannerTest {

    private final FleetMemberAPI member = mock(FleetMemberAPI.class);
    private final ShipVariantAPI variant = mock(ShipVariantAPI.class);
    private final OverReservedBanner.Placement placement = mock(OverReservedBanner.Placement.class);

    @Test
    void looksTheWarningUpAgainOnlyWhenTheStatsRevisionChangesOrItIsForgotten() {
        AtomicInteger lookups = new AtomicInteger();
        OverReservedBanner banner = new OverReservedBanner(placement, (shownMember, shownVariant) -> {
            lookups.incrementAndGet();
            return null;
        });

        banner.update(0.1f, null, 1, member, variant);
        banner.update(0.1f, null, 1, member, variant);
        assertEquals(1, lookups.get());
        banner.update(0.1f, null, 2, member, variant);
        assertEquals(2, lookups.get());
        banner.forgetWarning();
        banner.update(0.1f, null, 2, member, variant);
        assertEquals(3, lookups.get());
    }

    @Test
    void aBannerWithNothingToShowTakesNoPressesAndNeverAsksWhereItSits() {
        OverReservedBanner banner = new OverReservedBanner(placement, (shownMember, shownVariant) -> null);
        banner.update(0.1f, null, 1, member, variant);

        assertFalse(banner.isShown());
        assertFalse(banner.contains(0f, 0f));
        banner.render(1f);
        verify(placement, never()).centreX();
        verify(placement, never()).top();
    }
}
