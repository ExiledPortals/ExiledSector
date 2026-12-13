package exiledsector.persistence;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.SectorAPI;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public final class SaveData {

    private static WeakReference<SectorAPI> loadedSector = new WeakReference<>(null);
    private static final Map<String, Object> BLANK_WHILE_READING_A_SAVE = new HashMap<>();

    private SaveData() {
    }

    public static void sectorLoaded(SectorAPI sector) {
        loadedSector = new WeakReference<>(sector);
        BLANK_WHILE_READING_A_SAVE.clear();
    }

    static boolean readingASaveOverTheRunningGame() {
        SectorAPI sector = loadedSector.get();
        return Global.LOADING_SAVE && sector != null && Global.getSector() == sector;
    }

    public static <T> T getOrCreate(String key, Supplier<T> creator) {
        return stored(persistentData().computeIfAbsent(key, missingKey -> creator.get()));
    }

    public static <T> T findOrNull(String key, Class<? super T> storedType) {
        Object storedValue = persistentData().get(key);
        return storedType.isInstance(storedValue) ? stored(storedValue) : null;
    }

    public static void put(String key, Object value) {
        persistentData().put(key, value);
    }

    public static void remove(String key) {
        persistentData().remove(key);
    }

    private static Map<String, Object> persistentData() {
        return readingASaveOverTheRunningGame() ? BLANK_WHILE_READING_A_SAVE : Global.getSector().getPersistentData();
    }

    // persistentData is a raw Object map; each key is only ever written with the one type its owner reads back
    @SuppressWarnings("unchecked")
    private static <T> T stored(Object storedValue) {
        return (T) storedValue;
    }
}
