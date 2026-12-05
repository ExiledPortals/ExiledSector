package exiledsector.ui;

import com.fs.starfarer.api.fleet.FleetMemberAPI;

import java.lang.ref.WeakReference;
import java.util.function.Supplier;

final class ModuleTabParent {

    private final Supplier<FleetMemberAPI> shownMember;
    private WeakReference<FleetMemberAPI> lookedUpTab = new WeakReference<>(null);
    private WeakReference<FleetMemberAPI> foundParent = new WeakReference<>(null);

    ModuleTabParent(Supplier<FleetMemberAPI> shownMember) {
        this.shownMember = shownMember;
    }

    FleetMemberAPI of(FleetMemberAPI moduleTab) {
        if (lookedUpTab.get() != moduleTab) {
            lookedUpTab = new WeakReference<>(moduleTab);
            foundParent = new WeakReference<>(shownMember.get());
        }
        return foundParent.get();
    }
}
