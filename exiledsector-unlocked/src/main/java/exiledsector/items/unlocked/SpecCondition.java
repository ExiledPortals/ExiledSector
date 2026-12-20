package exiledsector.items.unlocked;

public interface SpecCondition<S> {

    String id();

    String name();

    boolean holdsFor(S spec);
}
