package exiledsector.skills.npc.ship;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;

import java.util.List;
import java.util.function.Function;

public final class LoadedHullMeasure<T> {

    private record Measured<T>(SettingsAPI settings, T measure) {
    }

    private final Function<List<ShipHullSpecAPI>, T> measuring;
    private final T measureWithoutHulls;
    private volatile Measured<T> measured;

    public LoadedHullMeasure(T measureWithoutHulls, Function<List<ShipHullSpecAPI>, T> measuring) {
        this.measureWithoutHulls = measureWithoutHulls;
        this.measuring = measuring;
    }

    public T current() {
        SettingsAPI settings = Global.getSettings();
        Measured<T> latest = measured;
        if (latest != null && latest.settings() == settings) {
            return latest.measure();
        }
        List<ShipHullSpecAPI> loadedHulls = settings == null ? null : settings.getAllShipHullSpecs();
        if (loadedHulls == null) {
            return measureWithoutHulls;
        }
        T measure = measuring.apply(loadedHulls);
        measured = new Measured<>(settings, measure);
        return measure;
    }
}
