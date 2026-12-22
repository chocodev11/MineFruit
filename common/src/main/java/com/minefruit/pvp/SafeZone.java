package com.minefruit.pvp;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;

/** Round area from the bottom to the top of the world where players cannot hurt each other. */
public record SafeZone(String dimension, int x, int z, int radius) {
    public static SafeZone at(String dimension, BlockPos pos, int radius) {
        return new SafeZone(dimension, pos.getX(), pos.getZ(), radius);
    }

    public boolean contains(Entity entity) {
        return contains(entity.level().dimension().location().toString(), entity.getX(), entity.getZ());
    }

    public boolean contains(String dimension, double px, double pz) {
        double dx = px - (x + 0.5);
        double dz = pz - (z + 0.5);
        return dx * dx + dz * dz <= (double) radius * radius && this.dimension.equals(dimension);
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putString("dimension", dimension);
        tag.putInt("x", x);
        tag.putInt("z", z);
        tag.putInt("radius", radius);
        return tag;
    }

    public static SafeZone fromTag(CompoundTag tag) {
        return new SafeZone(tag.getString("dimension"), tag.getInt("x"), tag.getInt("z"), tag.getInt("radius"));
    }
}
