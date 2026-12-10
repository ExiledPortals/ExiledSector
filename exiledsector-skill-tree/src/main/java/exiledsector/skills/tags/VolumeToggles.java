package exiledsector.skills.tags;

import exiledsector.items.ItemVolumes;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class VolumeToggles {

    public static final List<Set<String>> TOGGLED_VOLUMES = Arrays.stream(VolumeToggle.values()).map(VolumeToggle::volumes).toList();
    public static final String AUTO = "Auto";
    public static final String ON = "On";
    public static final String OFF = "Off";
    public static final List<String> OPTIONS = List.of(AUTO, ON, OFF);
    public static final List<String> REQUIRED_MOD_OPTIONS = List.of(AUTO, OFF);

    public static final ItemVolumes.Toggles ITEM_VOLUMES = new ItemVolumes.Toggles() {
        @Override
        public Set<String> volumes() {
            Set<String> volumes = new HashSet<>();
            TOGGLED_VOLUMES.forEach(volumes::addAll);
            return volumes;
        }

        @Override
        public boolean modInstalled(String volume) {
            return modInstalledFor(volume);
        }

        @Override
        public boolean switchedOn(String volume) {
            return !disabledVolumes().contains(volume);
        }
    };

    private VolumeToggles() {
    }

    public static Set<String> disabledVolumes() {
        Set<String> disabled = new HashSet<>();
        for (VolumeToggle toggle : VolumeToggle.values()) {
            disabled.addAll(toggle.disabledVolumes());
        }
        return Set.copyOf(disabled);
    }

    public static boolean modInstalledFor(String volume) {
        VolumeToggle toggle = VolumeToggle.forVolume(volume);
        return toggle == null || toggle.modInstalled();
    }
}
