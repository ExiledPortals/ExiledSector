package exiledsector.items.unlocked.spec;

public interface SpecRegistry<S> {

    S find(String specId);

    void put(String specId, S spec);
}
