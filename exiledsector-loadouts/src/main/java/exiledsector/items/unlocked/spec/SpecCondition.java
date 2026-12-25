package exiledsector.items.unlocked.spec;

public interface SpecCondition<S> {

    String id();

    String name();

    boolean holdsFor(S spec);
}
