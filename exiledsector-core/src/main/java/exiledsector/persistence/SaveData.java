package exiledsector.persistence;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.SectorAPI;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public final class SaveData {

    private static WeakReference<SectorAPI> sectorBeforeLoading = new WeakReference<>(null);
    private static final Map<String, Object> BLANK_WHILE_READING_A_SAVE = new HashMap<>();

    private SaveData() {
    }

    static boolean readingASaveOverTheRunningGame() {
        SectorAPI sector = Global.getSector();
        if (!Global.LOADING_SAVE) {
            if (sectorBeforeLoading.get() != sector) {
                sectorBeforeLoading = new WeakReference<>(sector);
                BLANK_WHILE_READING_A_SAVE.clear();
            }
            return false;
        }
        return sector != null && sector == sectorBeforeLoading.get();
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
