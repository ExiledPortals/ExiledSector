package exiledsector.skills.shiptree;

public final class ShipDataCache<T> {

    private ShipSkillData cachedData;
    private int cachedRevision;
    private Object cachedKey;
    private T cachedValue;

    public boolean isCurrent(ShipSkillData data) {
        return isCurrent(data, null);
    }

    public boolean isCurrent(ShipSkillData data, Object extraKey) {
        return cachedData != null && data == cachedData && data.revision() == cachedRevision && extraKey == cachedKey;
    }

    public T value() {
        return cachedValue;
    }

    public T store(ShipSkillData data, T value) {
        return store(data, null, value);
    }

    public T store(ShipSkillData data, Object extraKey, T value) {
        cachedData = data;
        cachedRevision = data.revision();
        cachedKey = extraKey;
        cachedValue = value;
        return value;
    }

    public void clear() {
        cachedData = null;
        cachedKey = null;
        cachedValue = null;
    }
}
