package com.minefruit.boss;

import com.minefruit.data.BossDef;
import com.minefruit.data.DefinitionRegistry;
import com.minefruit.data.MineFruitConfig;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.Map;

public final class StructureBossSpawner {
    private static final int BESIDE = 8;
    private static int tickCounter = 0;

    private StructureBossSpawner() {
    }

    public static void tickServer(MinecraftServer server) {
        if (++tickCounter % 40 != 0) {
            return;
        }
        Map<String, BossDef> bosses = DefinitionRegistry.allBosses();
        if (bosses.isEmpty()) {
            return;
        }
        server.getAllLevels().forEach(RuinSavedData::tick);
        long now = server.overworld().getGameTime();
        BossSavedData saved = BossSavedData.get(server);

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerLevel level = player.serverLevel();
            BlockPos pos = player.blockPosition();

            for (BossDef def : bosses.values()) {
                BoundingBox hall = null;
                StructureStart start = startAt(level, def.structure(), pos);
                if (start == null && def.arena() != null) {
                    start = startAt(level, def.arena(), pos);
                    hall = start == null ? null : hall(start).getBoundingBox();
                }
                if (start == null || hall != null && !hall.isInside(pos)) {
                    continue;
                }
                String key = level.dimension().location() + "|" + def.id() + "|"
                        + start.getChunkPos().x + "|" + start.getChunkPos().z;
                if (!saved.canSpawn(key, now)) {
                    continue;
                }
                if (hall != null) {
                    RuinSavedData.rebuild(level, hall);
                }
                BloxBossEntity boss = ModEntities.BLOX_BOSS.get().create(level);
                if (boss == null) {
                    continue;
                }
                int nearby = level.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(48.0)).size();
                boss.applyBossDef(def.id(), Math.max(1, nearby));
                Vec3 spot = hall != null ? middle(level, boss, hall) : findSpot(level, boss, pos, start.getBoundingBox());
                if (spot == null) {
                    continue;
                }
                boss.moveTo(spot);
                boss.lookAt(EntityAnchorArgument.Anchor.EYES, player.getEyePosition());
                level.addFreshEntity(boss);
                int respawn = def.respawnTicks() > 0 ? def.respawnTicks() : MineFruitConfig.get().bossRespawnTicks;
                saved.markSpawned(key, now, respawn);
            }
        }
    }

    private static StructureStart startAt(ServerLevel level, String id, BlockPos pos) {
        ResourceLocation location = ResourceLocation.tryParse(id);
        Structure structure = location == null ? null : level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(location);
        if (structure == null) {
            return null;
        }
        for (StructureStart start : level.structureManager().startsForStructure(SectionPos.of(pos), structure)) {
            if (start.getBoundingBox().inflatedBy(BESIDE).isInside(pos)) {
                return start;
            }
        }
        return null;
    }

    /** The hall of an arena is its widest piece. */
    private static StructurePiece hall(StructureStart start) {
        return start.getPieces().stream()
                .max(Comparator.comparingInt(piece -> piece.getBoundingBox().getXSpan() * piece.getBoundingBox().getZSpan())).orElseThrow();
    }

    /** The hall of the boss if this place lies in it, or null. */
    static StructurePiece hallAround(ServerLevel level, BossDef def, BlockPos pos) {
        StructureStart start = def.arena() == null ? null : startAt(level, def.arena(), pos);
        StructurePiece hall = start == null ? null : hall(start);
        return hall != null && hall.getBoundingBox().isInside(pos) ? hall : null;
    }

    private static Vec3 middle(ServerLevel level, BloxBossEntity boss, BoundingBox hall) {
        BlockPos center = hall.getCenter();
        for (int y = hall.minY() + 1; y < hall.maxY(); y++) {
            BlockPos at = center.atY(y);
            if (isFree(level, boss, at)) {
                return Vec3.atBottomCenterOf(at);
            }
        }
        return null;
    }

    private static boolean isFree(ServerLevel level, BloxBossEntity boss, BlockPos at) {
        BlockPos floor = at.below();
        return level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)
                && level.noCollision(boss, boss.getDimensions(Pose.STANDING).makeBoundingBox(Vec3.atBottomCenterOf(at)));
    }

    /** Free ground a few steps from the player, inside or right beside the structure; null while the player stands in a narrow place. */
    private static Vec3 findSpot(ServerLevel level, BloxBossEntity boss, BlockPos near, BoundingBox bb) {
        for (int i = 0; i < 64; i++) {
            float angle = level.random.nextFloat() * Mth.TWO_PI;
            int dist = 6 + level.random.nextInt(14);
            int x = near.getX() + Math.round(Mth.cos(angle) * dist);
            int z = near.getZ() + Math.round(Mth.sin(angle) * dist);
            if (x < bb.minX() - BESIDE || x > bb.maxX() + BESIDE || z < bb.minZ() - BESIDE || z > bb.maxZ() + BESIDE || !level.hasChunk(x >> 4, z >> 4)) {
                continue;
            }
            for (int y = near.getY() + 4; y >= near.getY() - 8; y--) {
                BlockPos at = new BlockPos(x, y, z);
                if (isFree(level, boss, at)) {
                    return Vec3.atBottomCenterOf(at);
                }
            }
        }
        return null;
    }
}
