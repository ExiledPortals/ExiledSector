package exiledsector.skills.skilleffect.damage;

@FunctionalInterface
public interface WeaponMixSource {

    void contribute(WeaponMixContext context, DamageMixPreview mix);
}
