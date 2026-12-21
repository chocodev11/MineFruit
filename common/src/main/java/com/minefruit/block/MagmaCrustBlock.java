package com.minefruit.block;

import com.minefruit.fruit.FruitTrait;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;

/** Skin of cooled magma on water or lava, gone as soon as nobody with the Magma Fruit stands near it. */
public class MagmaCrustBlock extends Block {
    public static final BooleanProperty LAVA = BooleanProperty.create("lava");

    public MagmaCrustBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LAVA, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LAVA);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getEntitiesOfClass(Player.class, new AABB(pos).inflate(1.5), player -> FruitTrait.has(player, FruitTrait.MAGMA_WALK)).isEmpty()) {
            level.setBlockAndUpdate(pos, liquid(state));
        } else {
            level.scheduleTick(pos, this, 20);
        }
    }

    @Override
    public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state, BlockEntity blockEntity, ItemStack tool) {
        super.playerDestroy(level, player, pos, state, blockEntity, tool);
        level.setBlockAndUpdate(pos, liquid(state));
    }

    private static BlockState liquid(BlockState state) {
        return (state.getValue(LAVA) ? Blocks.LAVA : Blocks.WATER).defaultBlockState();
    }
}
