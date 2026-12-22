package com.minefruit.boss;

import com.minefruit.data.BossDef;
import com.minefruit.data.MineFruitConfig;
import com.minefruit.fx.FxMesh;
import com.minefruit.fx.VfxStep;
import com.minefruit.skill.CastContext;
import com.minefruit.skill.SkillEngine;
import com.minefruit.skill.SkillSource;
import com.mojang.math.Transformation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The hall of a strong boss falls apart around the fight. From half health the ceiling comes down in lumps; the last quarter begins with the
 * end of the hall: either all of the ceiling caves in, or the boss carries everybody out through the roof and throws them back onto the open
 * floor. Only blocks of the hall itself break, and {@link RuinSavedData} brings them back.
 */
final class ArenaRuin {
    private static final int CRUMBLE = 14;
    private static final int LIFT_END = 62;
    private static final int LIFT_HEIGHT = 21;
    private static final int LIFT_HEIGHT_INSIDE = 9;
    private static final int LANDING = 10;
    private static final int RUBBLE_MOST = 150;
    private static final int PIECES = 40;
    private static final int TURN_TICKS = 40;

    private final BloxBossEntity boss;
    private final ServerLevel level;
    private final BossDef.Ruin def;
    private final BoundingBox box;
    private final BlockPos corner;
    private final Rotation turn;
    private final Vec3 floor;                   // middle of the hall, on the floor
    private final boolean breaks;
    private final RuinSavedData.Hall kept;
    private final RandomSource random;
    private final List<Lump> lumps = new ArrayList<>();
    private final List<FallingBlockEntity> falling = new ArrayList<>();
    private final List<Piece> pieces = new ArrayList<>();
    private final List<BlockState> stock = new ArrayList<>();       // what the hall was made of
    private final List<ServerPlayer> carried = new ArrayList<>();
    private List<List<BlockPos>> waves = List.of();
    private int phase;
    private int next = 60;
    private int rubble;
    private int lift = -1;
    private int age;

    private ArenaRuin(BloxBossEntity boss, ServerLevel level, PoolElementStructurePiece hall) {
        this.boss = boss;
        this.level = level;
        this.def = boss.getBossDef().ruin();
        this.box = hall.getBoundingBox();
        this.corner = hall.getPosition();
        this.turn = hall.getRotation();
        this.floor = new Vec3(box.minX() + box.getXSpan() * 0.5, box.minY() + def.floor() + 1, box.minZ() + box.getZSpan() * 0.5);
        this.breaks = MineFruitConfig.get().bossBreaksArena && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
        this.kept = breaks ? RuinSavedData.get(level).hall(box, boss.getUUID()) : null;
        this.random = level.getRandom();
    }

    /** Null while the boss is not in a hall that can break. */
    static ArenaRuin of(BloxBossEntity boss) {
        BossDef def = boss.getBossDef();
        if (def == null || def.ruin() == null || !(boss.level() instanceof ServerLevel level)) {
            return null;
        }
        return StructureBossSpawner.hallAround(level, def, boss.blockPosition()) instanceof PoolElementStructurePiece hall ? new ArenaRuin(boss, level, hall) : null;
    }

    /** Goes on after the world was loaded again: a hall that was about to go is gone. */
    void resume(int reached) {
        phase = reached;
        if (reached > 1 && def.open()) {
            boss.setNoGravity(false);
            collapse().forEach(wave -> wave.forEach(this::take));
            for (Display.BlockDisplay piece : level.getEntitiesOfClass(Display.BlockDisplay.class, AABB.of(box), e -> e.getTags().contains(RuinSavedData.DEBRIS))) {
                pieces.add(new Piece(piece));
            }
        }
    }

    void begin(int reached) {
        phase = Math.max(phase, reached);
        next = 70;
        sound(floor, SoundEvents.WARDEN_SONIC_BOOM, 3.0f, 0.5f);
        sound(floor, SoundEvents.GENERIC_EXPLODE.value(), 3.0f, 0.5f);
        if (reached < 2) {
            lumps.add(new Lump(floor, 4.5, deep(3), 0));
            float angle = random.nextFloat() * Mth.TWO_PI;
            for (int i = 0; i < 4; i++) {
                lumps.add(new Lump(around(angle + Mth.HALF_PI * i, 7.5), 3.0, deep(3), 16 + i * 14));
            }
        } else if (def.open()) {
            startLift();
        } else {
            float angle = random.nextFloat() * Mth.TWO_PI;
            for (int i = 0; i < 5; i++) {
                lumps.add(new Lump(around(angle + Mth.TWO_PI * i / 5, 7.5), 4.0, 7, i * 2));
                lumps.add(new Lump(around(angle + Mth.TWO_PI * (i + 0.5f) / 5, 7.0), 4.0, 7, 26 + i * 2));
            }
            lumps.add(new Lump(floor, 4.0, 7, 30));
            for (int i = 0; i < 8; i++) {
                lumps.add(new Lump(around(angle + Mth.TWO_PI * i / 8, 11.0), 3.0, 7, 52 + i * 2));
            }
        }
    }

    void tick() {
        age++;
        lumps.removeIf(lump -> !lump.tick());
        falling.removeIf(this::landed);
        pieces.forEach(Piece::tick);
        if (lift >= 0) {
            tickLift();
        } else if (phase > 0 && --next <= 0) {
            next = (phase > 1 ? 34 : 48) + random.nextInt(18);
            dropNearSomebody();
        }
        if (phase > 1 && def.open() && lift < 0) {
            catchFallen();
        }
    }

    /** The boss is gone, also in the middle of the flight. */
    void stop() {
        boss.setNoGravity(false);
        for (ServerPlayer player : carried) {
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 120, 0, false, false, true));
        }
    }

    // ------------------------------------------------------------------ blocks
    private BlockPos local(BlockPos pos) {
        Rotation back = turn == Rotation.CLOCKWISE_90 ? Rotation.COUNTERCLOCKWISE_90 : turn == Rotation.COUNTERCLOCKWISE_90 ? Rotation.CLOCKWISE_90 : turn;
        return StructureTemplate.transform(pos.subtract(corner), Mirror.NONE, back, BlockPos.ZERO);
    }

    /** Uneven edges, the same ones every time. */
    private static double rough(BlockPos at) {
        return Mth.sin(at.getX() * 0.9f + 1.3f) * Mth.cos(at.getZ() * 0.7f + at.getY() * 0.8f) + Mth.sin(at.getX() * 0.37f - at.getZ() * 0.53f + at.getY() * 0.41f);
    }

    /** Parts that outlast everything, in the coordinates of the template: a box, or a ball given by its middle and radius. */
    private boolean stays(BlockPos at) {
        for (int[] s : def.stay()) {
            if (s.length == 4) {
                double r = s[3] + 0.5 * rough(at);
                if (at.distToCenterSqr(s[0] + 0.5, s[1] + 0.5, s[2] + 0.5) < r * r) {
                    return true;
                }
            } else if (at.getX() >= s[0] && at.getY() >= s[1] && at.getZ() >= s[2] && at.getX() <= s[3] && at.getY() <= s[4] && at.getZ() <= s[5]) {
                return true;
            }
        }
        return false;
    }

    private boolean loose(BlockPos pos, BlockState state) {
        if (state.isAir() || state.is(Blocks.LIGHT) || !state.getFluidState().isEmpty() || state.getDestroySpeed(level, pos) < 0 || !box.isInside(pos)
                || state.hasBlockEntity() && level.getBlockEntity(pos) instanceof Container || stays(local(pos))) {
            return false;
        }
        for (Direction side : Direction.values()) {             // what holds back water, lava or gravel stays
            BlockPos beside = pos.relative(side);
            BlockState neighbour = level.getBlockState(beside);
            if (!neighbour.getFluidState().isEmpty() || neighbour.getBlock() instanceof FallingBlock && !box.isInside(beside)) {
                return false;
            }
        }
        return true;
    }

    /** Breaks a block out of the hall, or null if there is nothing to break. */
    private BlockState take(BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!loose(pos, state)) {
            return null;
        }
        if (breaks) {
            kept.keep(level, pos, state);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), RuinSavedData.QUIET);
        }
        if (stock.size() < 64 && state.isCollisionShapeFullBlock(level, pos)) {
            stock.add(state);
        }
        return state;
    }

    private void drop(BlockPos pos, BlockState state, Vec3 speed) {
        if (!level.isEmptyBlock(pos) || !state.isCollisionShapeFullBlock(level, pos)) {
            return;
        }
        FallingBlockEntity block = FallingBlockEntity.fall(level, pos, state);
        block.disableDrop();
        block.setDeltaMovement(speed);
        falling.add(block);
    }

    /** Some of what came down stays where it lies, away from the middle of the hall. */
    private boolean landed(FallingBlockEntity block) {
        if (!block.isRemoved()) {
            return false;
        }
        BlockPos pos = block.blockPosition();
        BlockState there = level.getBlockState(pos);
        double middle = pos.getCenter().subtract(floor).horizontalDistance();
        if (breaks && rubble < RUBBLE_MOST && !(def.open() && phase > 1) && box.isInside(pos) && pos.getY() < floor.y + 2 && random.nextFloat() < (middle > 6 ? 0.5f : middle > 3 ? 0.12f : 0)
                && there.canBeReplaced() && there.getFluidState().isEmpty() && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                && level.getEntitiesOfClass(LivingEntity.class, new AABB(pos)).isEmpty()) {
            kept.keep(level, pos, there);
            level.setBlock(pos, block.getBlockState(), RuinSavedData.QUIET);
            rubble++;
        } else {
            shatter(pos, block.getBlockState());
        }
        return true;
    }

    private void shatter(BlockPos pos, BlockState state) {
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
    }

    private Vec3 around(float angle, double radius) {
        return floor.add(Mth.cos(angle) * radius, 0, Mth.sin(angle) * radius);
    }

    private void sound(Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
    }

    private void effect(VfxStep.When when, Vec3 at, double radius, FxMesh.Motion motion) {
        FxMesh.play(level, def.fall().grown((float) (radius / def.fall().param("radius", 2.4))), when, at, new Vec3(0, 0, 1), motion);
    }

    // ------------------------------------------------------------------ lumps of the ceiling
    /** Under the open sky a lump leaves a hole through all of the roof. */
    private int deep(int layers) {
        return def.open() ? box.getYSpan() : layers;
    }

    private boolean isFighter(ServerPlayer player) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator();
    }

    private void dropNearSomebody() {
        List<ServerPlayer> inside = level.getEntitiesOfClass(ServerPlayer.class, AABB.of(box), this::isFighter);
        if (inside.isEmpty() || boss.getTarget() == null) {
            return;
        }
        ServerPlayer player = inside.get(random.nextInt(inside.size()));
        for (int i = 0; i < 6; i++) {
            Vec3 at = new Vec3(player.getX() + (random.nextDouble() - 0.5) * (2 + i * 2), floor.y, player.getZ() + (random.nextDouble() - 0.5) * (2 + i * 2));
            if (Math.abs(at.x - floor.x) < 11 && Math.abs(at.z - floor.z) < 11) {
                Lump lump = new Lump(at, 2.3, deep(2), 0);
                if (lump.aim()) {
                    lumps.add(lump);
                    return;
                }
            }
        }
    }

    private void hurtBelow(Vec3 at, double radius, double share) {
        CastContext ctx = new CastContext(boss, level, new SkillSource(boss.getBossId(), false, false, 0, List.of(), ItemStack.EMPTY), 0, def.fall(), 1.0);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius, 3.5, radius),
                e -> !(e instanceof Enemy) && e.isAlive() && e.position().subtract(at).horizontalDistanceSqr() <= radius * radius)) {
            SkillEngine.dealSkillDamage(ctx, target, (float) (def.fall().param("damage", 8.0) * share));
        }
    }

    /** A part of the ceiling: it cracks over a mark on the floor, comes down and breaks. */
    private final class Lump {
        private final Vec3 at;
        private final double radius;
        private final int deep;
        private final List<BlockPos> blocks = new ArrayList<>();
        private int wait;
        private int time = -1;
        private int fall;

        private Lump(Vec3 at, double radius, int deep, int wait) {
            this.at = at;
            this.radius = radius;
            this.deep = deep;
            this.wait = wait;
        }

        /** Picks the lowest blocks over the mark; once the roof is off, pieces of it come back out of the sky. */
        private boolean aim() {
            int r = Mth.ceil(radius);
            int low = box.maxY();
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    BlockPos.MutableBlockPos pos = BlockPos.containing(at).offset(dx, 0, dz).mutable();
                    if (dx * dx + dz * dz > radius * radius + rough(local(pos))) {
                        continue;
                    }
                    int left = deep;
                    for (int y = (int) floor.y + 4; y <= box.maxY() && left > 0; y++) {
                        pos.setY(y);
                        if (loose(pos, level.getBlockState(pos))) {
                            blocks.add(pos.immutable());
                            low = Math.min(low, y);
                            left--;
                        } else if (left < deep && deep < box.getYSpan()) {
                            break;
                        }
                    }
                }
            }
            boolean sky = blocks.isEmpty() && def.open() && phase > 1 && !stock.isEmpty();
            if (blocks.isEmpty() && !sky) {
                return false;
            }
            fall = Mth.ceil(Math.sqrt(100 + 50 * (sky ? 24 : low - floor.y)) - 10) + 1;     // starts with half a block per tick
            time = 0;
            effect(VfxStep.When.TICK, at, radius, FxMesh.Motion.hold(CRUMBLE + fall));
            sound(at.add(0, 6, 0), SoundEvents.DEEPSLATE_BREAK, 1.6f, 0.5f);
            for (int i = 0; i < blocks.size(); i += Math.max(1, blocks.size() / 8)) {
                level.destroyBlockProgress(crack(i), blocks.get(i), 4 + random.nextInt(5));
            }
            return true;
        }

        private int crack(int i) {
            return -1 - (System.identityHashCode(this) + i & 0xFFFFFF);
        }

        private boolean tick() {
            if (wait-- > 0) {
                return true;
            }
            if (time < 0 && !aim()) {
                return false;
            }
            if (time < CRUMBLE && time % 3 == 0 && !blocks.isEmpty()) {
                BlockPos from = blocks.get(random.nextInt(blocks.size()));
                level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, level.getBlockState(from)), from.getX() + 0.5, from.getY() - 0.2, from.getZ() + 0.5, 6, radius * 0.4, 0.1, radius * 0.4, 0);
            }
            if (time == CRUMBLE) {
                release();
            }
            if (time++ < CRUMBLE + fall) {
                return true;
            }
            effect(VfxStep.When.IMPACT, at, radius, FxMesh.Motion.NONE);
            sound(at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.4f, 0.6f);
            sound(at, SoundEvents.GENERIC_EXPLODE.value(), 1.0f, 0.6f);
            hurtBelow(at, radius, 1.0);
            return false;
        }

        private void release() {
            Vec3 speed = new Vec3(0, -0.5, 0);
            if (blocks.isEmpty()) {
                for (int i = 0; i < 9; i++) {
                    drop(BlockPos.containing(at.add((random.nextDouble() - 0.5) * radius * 1.6, 24 + i % 3, (random.nextDouble() - 0.5) * radius * 1.6)), stock.get(random.nextInt(stock.size())), speed);
                }
                return;
            }
            int each = Math.max(1, blocks.size() / 18);
            for (int i = 0; i < blocks.size(); i++) {
                BlockPos pos = blocks.get(i);
                if (i % Math.max(1, blocks.size() / 8) == 0) {
                    level.destroyBlockProgress(crack(i), pos, -1);
                }
                BlockState state = take(pos);
                if (state == null) {
                    continue;
                }
                if (i % each == 0) {
                    drop(breaks ? pos : pos.below(), state, speed);
                } else if (i % each == 1) {
                    shatter(pos, state);
                }
            }
        }
    }

    // ------------------------------------------------------------------ out through the roof
    /** Everything above a ragged stump of a wall, from the top down. */
    private List<List<BlockPos>> collapse() {
        List<List<BlockPos>> order = new ArrayList<>();
        for (int i = 0; i < 17; i++) {
            order.add(new ArrayList<>());
        }
        int low = (int) floor.y;
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), low, box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            BlockPos at = local(pos);
            double rough = rough(new BlockPos(at.getX(), 0, at.getZ()));
            double shaft = pos.getCenter().subtract(floor).horizontalDistance();
            if (pos.getY() >= low + 3.5 + rough && loose(pos, state)) {
                double late = shaft < 5.5 ? 0 : 1 + 12.5 * (box.maxY() - pos.getY()) / (box.maxY() - low) + 1.2 * rough(at);
                order.get(Mth.clamp((int) late, 0, order.size() - 1)).add(pos.immutable());
            }
        }
        return order;
    }

    private void startLift() {
        lift = 0;
        waves = collapse();
        boss.setNoGravity(true);
        boss.noPhysics = true;
        carried.addAll(level.getEntitiesOfClass(ServerPlayer.class, AABB.of(box).inflate(8.0), this::isFighter));
    }

    private void tickLift() {
        if (lift % 3 == 0 && lift / 3 < waves.size()) {
            burst(waves.get(lift / 3));
        }
        carried.removeIf(player -> !isFighter(player) || player.level() != level);
        double top = breaks ? LIFT_HEIGHT : LIFT_HEIGHT_INSIDE;
        if (lift < LIFT_END) {
            boss.setDeltaMovement(floor.add(0, top + 1, 0).subtract(boss.position()).scale(0.12));
            boss.resetFallDistance();
            for (int i = 0; i < carried.size(); i++) {
                ServerPlayer player = carried.get(i);
                Vec3 way = around(age * 0.03f + Mth.TWO_PI * i / carried.size(), 4.0).subtract(player.position());
                double far = way.horizontalDistance();
                double up = far > 3.0 ? 1.5 : top + Mth.sin(age * 0.15f + i) * 0.6;     // in to the middle first, then up
                carry(player, new Vec3(way.x * 0.16, Mth.clamp((way.y + up) * 0.12, -0.5, 1.1), way.z * 0.16));
            }
        } else {
            if (lift == LIFT_END) {
                boss.noPhysics = false;
                sound(boss.position(), SoundEvents.MACE_SMASH_AIR, 3.0f, 0.5f);
            }
            if (boss.getY() > floor.y + 0.5) {
                boss.setDeltaMovement(0, -Math.min(2.6, boss.getY() - floor.y), 0);
            }
            for (ServerPlayer player : carried) {
                carry(player, player.onGround() ? Vec3.ZERO : new Vec3(0, -2.2, 0));
            }
            if (lift == LIFT_END + LANDING) {
                boss.setNoGravity(false);
                effect(VfxStep.When.IMPACT, floor, 6.0, FxMesh.Motion.NONE);
                sound(floor, SoundEvents.GENERIC_EXPLODE.value(), 3.0f, 0.5f);
                sound(floor, SoundEvents.MACE_SMASH_GROUND_HEAVY, 3.0f, 0.5f);
                carried.clear();
                lift = -1;
                next = 80;
                return;
            }
        }
        lift++;
    }

    private static void carry(ServerPlayer player, Vec3 speed) {
        player.setDeltaMovement(speed);
        player.hurtMarked = true;
        SkillEngine.carried(player);
    }

    private void burst(List<BlockPos> wave) {
        int flying = Math.max(1, wave.size() / 9);
        int floating = Math.max(1, wave.size() * waves.size() / PIECES);
        for (int i = 0; i < wave.size(); i++) {
            BlockPos pos = wave.get(i);
            BlockState state = take(pos);
            if (state == null || !breaks) {
                continue;
            }
            Vec3 out = pos.getCenter().subtract(floor).multiply(1, 0, 1).normalize();
            if (i % floating == 0 && pieces.size() < PIECES && state.isCollisionShapeFullBlock(level, pos)) {
                pieces.add(new Piece(pos, state));
            } else if (i % flying == 0) {
                drop(pos, state, out.scale(0.25 + random.nextDouble() * 0.45).add(0, 0.25 + random.nextDouble() * 0.4, 0));
            } else if (i % flying == 1) {
                shatter(pos, state);
            }
        }
        if (!wave.isEmpty()) {
            Vec3 at = wave.get(random.nextInt(wave.size())).getCenter();
            sound(at, SoundEvents.WITHER_BREAK_BLOCK, 1.6f, 0.5f + random.nextFloat() * 0.3f);
            sound(at, SoundEvents.GENERIC_EXPLODE.value(), 1.4f, 0.5f + random.nextFloat() * 0.3f);
        }
    }

    /** The floor hangs in the air now: whoever goes over the edge is fetched back, and so is the boss. */
    private void catchFallen() {
        if (boss.getY() < floor.y - 5) {
            boss.teleportTo(floor.x, floor.y, floor.z);
            boss.resetFallDistance();
            sound(floor, SoundEvents.ENDERMAN_TELEPORT, 1.5f, 0.6f);
        }
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, AABB.of(box).inflate(24, 0, 24).expandTowards(0, -40, 0), this::isFighter)) {
            if (player.getY() < floor.y - 9 && !player.onGround() && !player.isFallFlying() && !player.isInWater() && player.getDeltaMovement().y < 0) {
                Vec3 at = around(random.nextFloat() * Mth.TWO_PI, 4.0);
                player.teleportTo(at.x, at.y + 0.5, at.z);
                player.resetFallDistance();
                hurtBelow(at, 0.6, 0.5);
                sound(at, SoundEvents.ENDERMAN_TELEPORT, 1.5f, 0.6f);
            }
        }
    }

    /** A block that floats off and then circles the ruin. */
    private final class Piece {
        private final Display.BlockDisplay display;
        private CompoundTag look;
        private float yaw;
        private int time;

        private Piece(Display.BlockDisplay display) {
            this.display = display;
            this.yaw = display.getYRot();
        }

        private Piece(BlockPos from, BlockState state) {
            display = new Display.BlockDisplay(EntityType.BLOCK_DISPLAY, level);
            look = new CompoundTag();
            look.put("block_state", NbtUtils.writeBlockState(state));
            look.putInt("teleport_duration", TURN_TICKS);
            look.putFloat("view_range", 2.0f);
            ListTag tags = new ListTag();
            tags.add(StringTag.valueOf(RuinSavedData.DEBRIS));
            look.put("Tags", tags);
            show(new Transformation(Vec3.atLowerCornerOf(from).subtract(anchor()).toVector3f(), null, null, null));
            level.addFreshEntity(display);
        }

        private Vec3 anchor() {
            return floor.add(0, 7, 0);
        }

        private void show(Transformation pose) {
            look.put("transformation", Transformation.EXTENDED_CODEC.encodeStart(NbtOps.INSTANCE, pose).getOrThrow());
            display.load(look);
            display.setPos(anchor());
        }

        /** Out over the edge of the floor, turned and resized, above or below it. */
        private Transformation orbit() {
            float angle = random.nextFloat() * Mth.TWO_PI;
            float far = 21 + random.nextFloat() * 13;
            float high = random.nextInt(4) == 0 ? -16 + random.nextFloat() * 6 : -1 + random.nextFloat() * 20;
            float size = 0.8f + random.nextFloat() * random.nextFloat() * 2.6f;
            Quaternionf tilt = new Quaternionf().rotationXYZ(random.nextFloat() * 6, random.nextFloat() * 6, random.nextFloat() * 6);
            Vector3f middle = tilt.transform(new Vector3f(size * 0.5f));
            return new Transformation(new Vector3f(Mth.cos(angle) * far, high, Mth.sin(angle) * far).sub(middle), tilt, new Vector3f(size), null);
        }

        private void tick() {
            time++;
            if (time == 3 && look != null) {
                look.putInt("start_interpolation", 0);
                look.putInt("interpolation_duration", 50);
                show(orbit());
            } else if (time % TURN_TICKS == 10) {
                yaw += 5 + (display.getId() & 3) * 3;
                display.setYRot(Mth.wrapDegrees(yaw));
            }
        }
    }
}
