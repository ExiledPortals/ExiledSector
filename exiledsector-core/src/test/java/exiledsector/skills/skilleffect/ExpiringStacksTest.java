package exiledsector.skills.skilleffect;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ExpiringStacksTest {

    @Test
    void eachStackExpiresOnItsOwnTimer() {
        ExpiringStacks stacks = new ExpiringStacks(5, 10f);
        stacks.add(0f);
        stacks.add(4f);

        stacks.dropExpired(9.9f);
        assertEquals(2, stacks.size());

        stacks.dropExpired(10f);
        assertEquals(1, stacks.size());

        stacks.dropExpired(14f);
        assertEquals(0, stacks.size());
    }

    @Test
    void aStackGainedAtTheCapReplacesTheOldest() {
        ExpiringStacks stacks = new ExpiringStacks(2, 10f);
        stacks.add(0f);
        stacks.add(1f);
        stacks.add(2f);

        assertEquals(2, stacks.size());
        stacks.dropExpired(11f);
        assertEquals(1, stacks.size());
    }

    @Test
    void addingDropsStacksThatHaveAlreadyExpired() {
        ExpiringStacks stacks = new ExpiringStacks(3, 5f);
        stacks.add(0f);
        stacks.add(0f);
        stacks.add(6f);

        assertEquals(1, stacks.size());
        stacks.clear();
        assertEquals(0, stacks.size());
    }
}
