package exiledsector.skills.skilleffect;

@FunctionalInterface
public interface WeaponMixSource {

    void contribute(WeaponMixContext context, DamageMixPreview mix);
}
