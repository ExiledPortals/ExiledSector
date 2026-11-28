package exiledsector.skills.skilleffect.special;

record IntrusionProfile(float weaponShare, float engineFlameoutShare, float defenseOverloadSeconds, float systemOverloadSeconds,
                        float systemLockoutSeconds, boolean remembersIce) {

    static final IntrusionProfile CYBERWARFARE_PROTOCOLS = new IntrusionProfile(0.3f, 0.75f, 1.5f, 1f, 6f, true);
    static final IntrusionProfile MAKESHIFT_CYBERWARFARE_SUITE = new IntrusionProfile(0.15f, 0.5f, 0.75f, 0.5f, 3f, false);
}
