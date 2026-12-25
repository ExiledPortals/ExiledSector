package exiledsector.items.crafting.material;

public enum MaterialTier {

    COMMON,
    RARE,
    UNIQUE,
    MYTHIC;

    public boolean announced() {
        return compareTo(UNIQUE) >= 0;
    }
}
