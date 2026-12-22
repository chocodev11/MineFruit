package com.minefruit.client.render;

import net.minecraft.world.entity.EntityType;
import software.bernie.geckolib.animatable.GeoReplacedEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public class BeastFormAnimatable implements GeoReplacedEntity {
    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("misc.idle");
    private static final RawAnimation WALK_ANIM = RawAnimation.begin().thenLoop("move.walk");
    private static final RawAnimation CAST_0 = RawAnimation.begin().thenPlay("cast_0");
    private static final RawAnimation CAST_1 = RawAnimation.begin().thenPlay("cast_1");
    private static final RawAnimation CLICK_0 = RawAnimation.begin().thenPlay("click_0");
    private static final RawAnimation CLICK_1 = RawAnimation.begin().thenPlay("click_1");
    private static final RawAnimation CLICK_2 = RawAnimation.begin().thenPlay("click_2");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private String formId;

    public BeastFormAnimatable(String formId) {
        this.formId = formId;
    }

    public String getFormId() {
        return formId;
    }

    public void setFormId(String formId) {
        this.formId = formId;
    }

    @Override
    public EntityType<?> getReplacingEntityType() {
        return EntityType.PLAYER;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 4, state ->
                state.setAndContinue(state.isMoving() ? WALK_ANIM : IDLE_ANIM)));
        controllers.add(new AnimationController<>(this, "action", 0, state -> PlayState.STOP)
                .triggerableAnim("cast_0", CAST_0)
                .triggerableAnim("cast_1", CAST_1)
                .triggerableAnim("cast_2", CAST_1)
                .triggerableAnim("cast_3", CAST_1)
                .triggerableAnim("cast_4", CAST_0)
                .triggerableAnim("click_0", CLICK_0)
                .triggerableAnim("click_1", CLICK_1)
                .triggerableAnim("click_2", CLICK_2));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
