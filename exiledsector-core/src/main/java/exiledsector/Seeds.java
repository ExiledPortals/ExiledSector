package exiledsector;

import com.fs.starfarer.api.campaign.SectorAPI;

import java.util.Random;

public final class Seeds {

    public static final long GOLDEN_GAMMA = 0x9E3779B97F4A7C15L;

    private Seeds() {
    }

    public static Random random(String seedText) {
        return new Random(scramble(seedText.hashCode()));
    }

    public static Random forSector(SectorAPI sector, String key) {
        return random(sector.getSeedString() + "|" + key);
    }

    public static Random random(long seed) {
        return new Random(scramble(seed));
    }

    public static Random derived(long seed, long salt) {
        return new Random(mix(seed ^ salt));
    }

    public static float between(Random random, float minimum, float maximum) {
        return minimum + random.nextFloat() * (maximum - minimum);
    }

    public static float unitHash(int first, int second, int third) {
        int mixed = first * 0x9E3779B1 + second * 0x85EBCA77 + third * 0xC2B2AE3D;
        mixed ^= mixed >>> 16;
        mixed *= 0x7FEB352D;
        mixed ^= mixed >>> 15;
        mixed *= 0x846CA68B;
        mixed ^= mixed >>> 16;
        return (mixed >>> 8) / (float) (1 << 24);
    }

    public static float splitMixUnit(int seed, int first, int second) {
        long mixed = seed * 0x9E3779B97F4A7C15L ^ first * 0xBF58476D1CE4E5B9L ^ second * 0x94D049BB133111EBL;
        mixed ^= mixed >>> 31;
        mixed *= 0x7FB5D329728EA185L;
        mixed ^= mixed >>> 27;
        mixed *= 0x81DADEF4BC2DD44DL;
        mixed ^= mixed >>> 33;
        return (mixed >>> 40) / (float) (1 << 24);
    }

    public static long scramble(long seed) {
        return mix(seed + GOLDEN_GAMMA);
    }

    public static long mix(long value) {
        long mixed = value;
        mixed = (mixed ^ (mixed >>> 30)) * 0xBF58476D1CE4E5B9L;
        mixed = (mixed ^ (mixed >>> 27)) * 0x94D049BB133111EBL;
        return mixed ^ (mixed >>> 31);
    }
}
