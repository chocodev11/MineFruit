package com.minefruit.boss;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

/** All bosses share one entity type, so the egg of the game cannot tell them apart. */
public class BossEggItem extends Item {
    private final BossId bossId;

    public BossEggItem(BossId bossId, Properties properties) {
        super(properties);
        this.bossId = bossId;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        BloxBossEntity boss = ModEntities.BLOX_BOSS.get().create(level);
        if (boss == null) {
            return InteractionResult.FAIL;
        }
        boss.applyBossDef(bossId.id, 1);
        Vec3 spot = Vec3.atBottomCenterOf(new BlockPlaceContext(context).getClickedPos());
        boss.moveTo(spot.x, spot.y, spot.z, context.getRotation() + 180.0f, 0.0f);
        boss.setYBodyRot(boss.getYRot());
        boss.setYHeadRot(boss.getYRot());
        level.addFreshEntity(boss);
        context.getItemInHand().consume(1, context.getPlayer());
        return InteractionResult.CONSUME;
    }
}
