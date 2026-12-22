package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import exiledsector.items.unlocked.SpecFields;
import exiledsector.ui.refit.UiReflection;
import exiledsector.ui.refit.UiReflection.DeclaredField;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.LinkedHashSet;
import java.util.Set;

final class WingSpecCopier {

    static final Set<String> AUTOFIT_CACHE_FIELDS = Set.of("autofitCategory", "autofitPriorityCategories");

    private WingSpecCopier() {
    }

    static FighterWingSpecAPI copy(FighterWingSpecAPI baseSpec, String copyId) throws Throwable {
        Class<?> specClass = baseSpec.getClass();
        Object copied = MethodHandles.privateLookupIn(specClass, MethodHandles.lookup()).findConstructor(specClass, MethodType.methodType(void.class))
                .invoke();
        if (!(copied instanceof FighterWingSpecAPI copiedSpec)) {
            throw new IllegalStateException("copying wing " + baseSpec.getId() + " did not make a wing spec");
        }
        for (DeclaredField field : UiReflection.instanceFields(specClass)) {
            if (field.isFinal() || AUTOFIT_CACHE_FIELDS.contains(field.name())) {
                continue;
            }
            Object value = SpecFields.read(baseSpec, field);
            SpecFields.write(copiedSpec, field, value instanceof Set<?> tags ? new LinkedHashSet<>(tags) : value);
        }
        copiedSpec.setId(copyId);
        if (!copyId.equals(copiedSpec.getId())) {
            throw new IllegalStateException("wing " + baseSpec.getId() + " did not take its private id");
        }
        ShipVariantAPI fighterCopy = PrivateFighters.register(baseSpec.getVariant(), PrivateFighters.idFor(copyId));
        copiedSpec.setVariantId(fighterCopy.getHullVariantId());
        return copiedSpec;
    }
}
