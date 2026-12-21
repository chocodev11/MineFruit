package com.minefruit.client.render;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoReplacedEntityRenderer;

public class BeastFormRenderer extends GeoReplacedEntityRenderer<AbstractClientPlayer, BeastFormAnimatable> {
    public BeastFormRenderer(EntityRendererProvider.Context context, BeastFormAnimatable animatable) {
        super(context, new BeastFormModel(), animatable);
    }
}
