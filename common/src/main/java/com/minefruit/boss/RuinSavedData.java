package com.minefruit.boss;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** What the halls of one dimension looked like before a boss broke them. They grow back once the fight is over and nobody is around. */
final class RuinSavedData extends SavedData {
    /** Marks the pieces that float around a broken hall. */
    static final String DEBRIS = "minefruit_ruin";
    /** No neighbour hears of the change, so nothing drops, flows or falls. */
    static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final String NAME = "minefruit_ruins";
    private static final Factory<RuinSavedData> FACTORY = new Factory<>(RuinSavedData::new, RuinSavedData::load, null);
    private static final int AWAY = 48;
    private static final int BLOCKS_AT_ONCE = 4000;

    private final List<Hall> halls = new ArrayList<>();

    static RuinSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    Hall hall(BoundingBox box, UUID boss) {
        Hall hall = find(box);
        if (hall == null) {
            hall = new Hall(box);
            halls.add(hall);
        }
        hall.boss = boss;
        setDirty();
        return hall;
    }

    private Hall find(BoundingBox box) {
        for (Hall hall : halls) {
            if (hall.box.equals(box)) {
                return hall;
            }
        }
        return null;
    }

    /** Before a new boss moves in. */
    static void rebuild(ServerLevel level, BoundingBox box) {
        RuinSavedData data = get(level);
        Hall hall = data.find(box);
        if (hall != null) {
            if (hall.restore(level, Integer.MAX_VALUE)) {
                data.halls.remove(hall);
            }
            data.setDirty();
        }
    }

    static void tick(ServerLevel level) {
        RuinSavedData data = get(level);
        for (Iterator<Hall> it = data.halls.iterator(); it.hasNext(); ) {
            Hall hall = it.next();
            if (hall.isLeft(level)) {
                if (hall.restore(level, BLOCKS_AT_ONCE)) {
                    it.remove();
                }
                data.setDirty();
            }
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        halls.forEach(hall -> list.add(hall.save()));
        tag.put("halls", list);
        return tag;
    }

    private static RuinSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        RuinSavedData data = new RuinSavedData();
        for (Tag hall : tag.getList("halls", Tag.TAG_COMPOUND)) {
            data.halls.add(Hall.load((CompoundTag) hall, registries.lookupOrThrow(Registries.BLOCK)));
        }
        return data;
    }

    static final class Hall {
        private final BoundingBox box;
        private final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        private final Map<BlockPos, CompoundTag> contents = new HashMap<>();
        private UUID boss;

        private Hall(BoundingBox box) {
            this.box = box;
        }

        /** Remembers a block that is about to change. */
        void keep(ServerLevel level, BlockPos pos, BlockState state) {
            if (blocks.putIfAbsent(pos.immutable(), state) == null && state.hasBlockEntity()) {
                BlockEntity entity = level.getBlockEntity(pos);
                if (entity != null) {
                    contents.put(pos.immutable(), entity.saveWithoutMetadata(level.registryAccess()));
                }
            }
        }

        private boolean isLeft(ServerLevel level) {
            if (!level.hasChunksAt(box.minX(), box.minZ(), box.maxX(), box.maxZ()) || !level.areEntitiesLoaded(new ChunkPos(box.getCenter()).toLong())) {
                return false;
            }
            Entity fighter = level.getEntity(boss);
            AABB near = AABB.of(box).inflate(AWAY);
            return (fighter == null || !fighter.isAlive()) && level.players().stream().noneMatch(p -> !p.isSpectator() && near.contains(p.position()));
        }

        /** Returns true when nothing is left to put back. */
        private boolean restore(ServerLevel level, int most) {
            for (Display piece : level.getEntitiesOfClass(Display.class, AABB.of(box), e -> e.getTags().contains(DEBRIS))) {
                piece.discard();
            }
            Iterator<Map.Entry<BlockPos, BlockState>> it = blocks.entrySet().iterator();
            for (int i = 0; i < most && it.hasNext(); i++) {
                Map.Entry<BlockPos, BlockState> entry = it.next();
                BlockPos pos = entry.getKey();
                if (entry.getValue().blocksMotion() && !level.getEntitiesOfClass(LivingEntity.class, new AABB(pos)).isEmpty()) {
                    continue;                   // nobody is walled in, the block comes back later
                }
                level.setBlock(pos, entry.getValue(), QUIET);
                CompoundTag content = contents.remove(pos);
                BlockEntity entity = content == null ? null : level.getBlockEntity(pos);
                if (entity != null) {
                    entity.loadWithComponents(content, level.registryAccess());
                    entity.setChanged();
                }
                it.remove();
            }
            return blocks.isEmpty();
        }

        private CompoundTag save() {
            Map<BlockState, Integer> index = new HashMap<>();
            ListTag palette = new ListTag();
            long[] places = new long[blocks.size()];
            int[] states = new int[blocks.size()];
            int i = 0;
            for (Map.Entry<BlockPos, BlockState> entry : blocks.entrySet()) {
                places[i] = entry.getKey().asLong();
                states[i++] = index.computeIfAbsent(entry.getValue(), state -> {
                    palette.add(NbtUtils.writeBlockState(state));
                    return palette.size() - 1;
                });
            }
            CompoundTag inside = new CompoundTag();
            contents.forEach((pos, content) -> inside.put(Long.toString(pos.asLong()), content));
            CompoundTag tag = new CompoundTag();
            tag.putIntArray("box", new int[]{box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()});
            tag.putUUID("boss", boss);
            tag.put("palette", palette);
            tag.putLongArray("places", places);
            tag.putIntArray("states", states);
            tag.put("contents", inside);
            return tag;
        }

        private static Hall load(CompoundTag tag, HolderGetter<Block> known) {
            int[] b = tag.getIntArray("box");
            Hall hall = new Hall(new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]));
            hall.boss = tag.getUUID("boss");
            List<BlockState> palette = new ArrayList<>();
            for (Tag state : tag.getList("palette", Tag.TAG_COMPOUND)) {
                palette.add(NbtUtils.readBlockState(known, (CompoundTag) state));
            }
            long[] places = tag.getLongArray("places");
            int[] states = tag.getIntArray("states");
            for (int i = 0; i < places.length; i++) {
                hall.blocks.put(BlockPos.of(places[i]), palette.get(states[i]));
            }
            CompoundTag inside = tag.getCompound("contents");
            for (String pos : inside.getAllKeys()) {
                hall.contents.put(BlockPos.of(Long.parseLong(pos)), inside.getCompound(pos));
            }
            return hall;
        }
    }
}
