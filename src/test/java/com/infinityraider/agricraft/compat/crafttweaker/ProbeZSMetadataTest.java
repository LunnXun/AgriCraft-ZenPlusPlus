package com.infinityraider.agricraft.compat.crafttweaker;

import com.infinityraider.agricraft.compat.crafttweaker.crop.CropContext;
import com.infinityraider.agricraft.compat.crafttweaker.crop.CropData;
import com.infinityraider.agricraft.compat.crafttweaker.crop.CropModifiers;
import com.infinityraider.agricraft.compat.crafttweaker.crop.CropPlayerView;
import com.infinityraider.agricraft.compat.crafttweaker.crop.CropTooltips;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropFertilizeEvent;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropFertilizeHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropGrownEvent;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropGrownHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropGrowthCheckEvent;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropGrowthCheckHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropHarvestPrepareEvent;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropHarvestPrepareHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropHarvestedEvent;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropHarvestedHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropInteractEvent;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropInteractHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropPlantEvent;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropPlantHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropRemoveEvent;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropRemoveHandler;
import crafttweaker.annotations.ZenDoc;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;
import stanhebben.zenscript.annotations.ZenSetter;

import static org.junit.jupiter.api.Assertions.*;

class ProbeZSMetadataTest {
    private static final List<Class<?>> ZEN_API_CLASSES = Arrays.asList(
            Crops.class,
            FertilizerBuilder.class,
            Fertilizers.class,
            MutationBuilder.class,
            Mutations.class,
            PlantBuilder.class,
            PlantCondition.class,
            PlantProduct.class,
            PlantProductModifier.class,
            Plants.class,
            PlantStack.class,
            SoilBuilder.class,
            Soils.class,
            CropContext.class,
            CropData.class,
            CropModifiers.class,
            CropPlayerView.class,
            CropTooltips.class,
            CropFertilizeEvent.class,
            CropFertilizeHandler.class,
            CropGrownEvent.class,
            CropGrownHandler.class,
            CropGrowthCheckEvent.class,
            CropGrowthCheckHandler.class,
            CropHarvestedEvent.class,
            CropHarvestedHandler.class,
            CropHarvestPrepareEvent.class,
            CropHarvestPrepareHandler.class,
            CropInteractEvent.class,
            CropInteractHandler.class,
            CropPlantEvent.class,
            CropPlantHandler.class,
            CropRemoveEvent.class,
            CropRemoveHandler.class
    );

    @Test
    void zenApiRetainsParameterNamesAndZenDocsForProbeZS() {
        for (Class<?> clazz : ZEN_API_CLASSES) {
            assertTrue(clazz.isAnnotationPresent(ZenClass.class),
                    () -> "Expected @ZenClass on " + clazz.getName());
            ZenDoc classDoc = clazz.getAnnotation(ZenDoc.class);
            assertNotNull(classDoc, () -> "Missing @ZenDoc on " + clazz.getName());
            assertFalse(classDoc.value().trim().isEmpty(), () -> "Blank @ZenDoc on " + clazz.getName());

            for (Method method : clazz.getDeclaredMethods()) {
                boolean isZenMethod = method.isAnnotationPresent(ZenMethod.class);
                boolean isZenSetter = method.isAnnotationPresent(ZenSetter.class);
                boolean isFunctionalMethod = clazz.isInterface()
                        && Modifier.isPublic(method.getModifiers())
                        && Modifier.isAbstract(method.getModifiers());

                if (isZenMethod || isFunctionalMethod) {
                    ZenDoc methodDoc = method.getAnnotation(ZenDoc.class);
                    assertNotNull(methodDoc, () -> "Missing @ZenDoc on " + clazz.getSimpleName() + "#" + method.getName());
                    assertFalse(methodDoc.value().trim().isEmpty(),
                            () -> "Blank @ZenDoc on " + clazz.getSimpleName() + "#" + method.getName());
                }

                if (isZenMethod || isZenSetter || isFunctionalMethod) {
                    for (Parameter parameter : method.getParameters()) {
                        assertTrue(parameter.isNamePresent(),
                                () -> "Missing MethodParameters bytecode attribute on "
                                        + clazz.getSimpleName() + "#" + method.getName()
                                        + " (did javac -parameters run?)");
                        assertFalse(parameter.getName().matches("arg\\d+"),
                                () -> "Synthetic parameter name '" + parameter.getName() + "' on "
                                        + clazz.getSimpleName() + "#" + method.getName());
                    }
                }
            }
        }
    }
}
