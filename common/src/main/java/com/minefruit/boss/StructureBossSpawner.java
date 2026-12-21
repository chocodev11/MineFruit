package com.minefruit.boss;

import com.minefruit.data.BossDef;
import com.minefruit.data.DefinitionRegistry;
import com.minefruit.data.MineFruitConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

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
        long now = server.overworld().getGameTime();
        BossSavedData saved = BossSavedData.get(server);

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerLevel level = player.serverLevel();
            BlockPos pos = player.blockPosition();
            Registry<Structure> reg = level.registryAccess().registryOrThrow(Registries.STRUCTURE);

            for (BossDef def : bosses.values()) {
                ResourceLocation structLoc = ResourceLocation.tryParse(def.structure());
                if (structLoc == null) {
                    continue;
                }
                Structure structure = reg.get(ResourceKey.create(Registries.STRUCTURE, structLoc));
                if (structure == null) {
                    continue;
                }
                StructureStart start = null;
                for (StructureStart s : level.structureManager().startsForStructure(SectionPos.of(pos), structure)) {
                    if (s.getBoundingBox().inflatedBy(BESIDE).isInside(pos)) {
                        start = s;
                        break;
                    }
                }
                if (start == null) {
                    continue;
                }
                String key = level.dimension().location() + "|" + def.id() + "|"
                        + start.getChunkPos().x + "|" + start.getChunkPos().z;
                if (!saved.canSpawn(key, now)) {
                    continue;
                }
                BloxBossEntity boss = ModEntities.BLOX_BOSS.get().create(level);
                if (boss == null) {
                    continue;
                }
                int nearby = level.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(48.0)).size();
                boss.applyBossDef(def.id(), Math.max(1, nearby));
                Vec3 spot = findSpot(level, boss, pos, start.getBoundingBox());
                if (spot == null) {
                    continue;
                }
                boss.moveTo(spot.x, spot.y, spot.z, 0.0f, 0.0f);
                level.addFreshEntity(boss);
                int respawn = def.respawnTicks() > 0 ? def.respawnTicks() : MineFruitConfig.get().bossRespawnTicks;
                saved.markSpawned(key, now, respawn);
            }
        }
    }

    /** Free ground a few steps from the player, inside or right beside the structure; null while the player stands in a narrow place. */
    private static Vec3 findSpot(ServerLevel level, BloxBossEntity boss, BlockPos near, BoundingBox bb) {
        EntityDimensions size = boss.getDimensions(Pose.STANDING);
        for (int i = 0; i < 64; i++) {
            float angle = level.random.nextFloat() * Mth.TWO_PI;
            int dist = 6 + level.random.nextInt(14);
            int x = near.getX() + Math.round(Mth.cos(angle) * dist);
            int z = near.getZ() + Math.round(Mth.sin(angle) * dist);
            if (x < bb.minX() - BESIDE || x > bb.maxX() + BESIDE || z < bb.minZ() - BESIDE || z > bb.maxZ() + BESIDE || !level.hasChunk(x >> 4, z >> 4)) {
                continue;
            }
            for (int y = near.getY() + 4; y >= near.getY() - 8; y--) {
                BlockPos floor = new BlockPos(x, y - 1, z);
                Vec3 spot = Vec3.atBottomCenterOf(floor.above());
                if (level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP) && level.noCollision(boss, size.makeBoundingBox(spot))) {
                    return spot;
                }
            }
        }
        return null;
    }
}
