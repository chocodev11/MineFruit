package com.minefruit.block;

import com.minefruit.MineFruit;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(MineFruit.MOD_ID, Registries.BLOCK);

    public static final RegistrySupplier<AwakeningAltarBlock> AWAKENING_ALTAR = BLOCKS.register(
            "awakening_altar",
            () -> new AwakeningAltarBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .strength(3.5f, 1200.0f)
                    .sound(SoundType.AMETHYST)
                    .lightLevel(s -> 9)
                    .noOcclusion())
    );

    /** Placed by the Magma Fruit only, so it has no item. */
    public static final RegistrySupplier<MagmaCrustBlock> MAGMA_CRUST = BLOCKS.register(
            "magma_crust",
            () -> new MagmaCrustBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(0.5f, 1200.0f)
                    .sound(SoundType.BASALT)
                    .lightLevel(s -> s.getValue(MagmaCrustBlock.LAVA) ? 9 : 3)
                    .pushReaction(PushReaction.BLOCK)
                    .noLootTable())
    );

    private ModBlocks() {
    }

    public static void init() {
        BLOCKS.register();
    }
}
