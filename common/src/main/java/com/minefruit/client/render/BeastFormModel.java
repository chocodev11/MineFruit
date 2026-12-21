package com.minefruit.client.render;

import com.minefruit.MineFruit;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class BeastFormModel extends GeoModel<BeastFormAnimatable> {
    @Override
    public ResourceLocation getModelResource(BeastFormAnimatable animatable) {
        return MineFruit.id("geo/form/" + safeId(animatable) + ".geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(BeastFormAnimatable animatable) {
        return MineFruit.id("textures/form/" + safeId(animatable) + ".png");
    }

    @Override
    public ResourceLocation getAnimationResource(BeastFormAnimatable animatable) {
        return MineFruit.id("animations/form/" + safeId(animatable) + ".animation.json");
    }

    private static String safeId(BeastFormAnimatable animatable) {
        String id = animatable.getFormId();
        return (id == null || id.isEmpty()) ? "buddha" : id;
    }
}
