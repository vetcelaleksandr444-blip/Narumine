package ru.narumine.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.network.NetworkHooks;

import java.util.UUID;

/** A 10 second portal that only carries its owner. */
public class RiftPortal extends Entity {
    private UUID owner;
    private ResourceKey<Level> destination;

    public RiftPortal(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public void init(UUID owner, ResourceKey<Level> destination) {
        this.owner = owner;
        this.destination = destination;
    }

    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (tickCount > 200 || destination == null) {
            discard();
            return;
        }
        level.sendParticles(ParticleTypes.PORTAL, getX(), getY() + 1.2, getZ(), 6, 0.4, 0.8, 0.4, 0.1);
        if (tickCount < 10 || !(level.getPlayerByUUID(owner) instanceof ServerPlayer p)) return;
        if (!p.getBoundingBox().intersects(getBoundingBox())) return;
        ServerLevel to = level.getServer().getLevel(destination);
        if (to != null) travel(p, level, to);
        discard();
    }

    private static void travel(ServerPlayer p, ServerLevel from, ServerLevel to) {
        BlockPos at;
        if (to.dimension() == Level.END) {
            at = ServerLevel.END_SPAWN_POINT;
            platform(to, at);
        } else {
            double scale = from.dimension() == Level.NETHER ? 8 : to.dimension() == Level.NETHER ? 0.125 : 1;
            if (from.dimension() == Level.END) {
                at = to.getSharedSpawnPos();
            } else {
                at = to.getWorldBorder().clampToBounds(p.getX() * scale, p.getY(), p.getZ() * scale);
            }
            to.getChunk(at);
            if (to.dimension() == Level.NETHER) {
                at = netherSpot(to, at);
            } else {
                at = to.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
                if (at.getY() <= to.getMinBuildHeight() + 1) {
                    at = at.atY(80);
                    platform(to, at);
                }
            }
        }
        p.stopRiding();
        p.teleportTo(to, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, p.getYRot(), p.getXRot());
        p.fallDistance = 0;
    }

    private static BlockPos netherSpot(ServerLevel level, BlockPos near) {
        for (int y = 32; y < 110; y++) {
            BlockPos pos = near.atY(y);
            if (level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir()
                    && level.getBlockState(pos.below()).isSolid()) return pos;
        }
        BlockPos pos = near.atY(70);
        platform(level, pos);
        return pos;
    }

    /** A 3x3 obsidian floor with room above, like the one in the End. */
    private static void platform(ServerLevel level, BlockPos feet) {
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-1, -1, -1), feet.offset(1, 2, 1)))
            level.setBlockAndUpdate(pos, pos.getY() < feet.getY()
                    ? Blocks.OBSIDIAN.defaultBlockState() : Blocks.AIR.defaultBlockState());
    }
}
