package ru.narumine.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;

/** A 20 second copy of its owner. Not saved to disk. */
public class ShadowClone extends PathfinderMob {
    private static final int LIFE = 20 * 20;
    private static final EntityDataAccessor<Optional<UUID>> OWNER =
            SynchedEntityData.defineId(ShadowClone.class, EntityDataSerializers.OPTIONAL_UUID);

    public ShadowClone(EntityType<? extends PathfinderMob> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 14)
                .add(Attributes.ATTACK_DAMAGE, 1)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.FOLLOW_RANGE, 32);
    }

    public void init(Player owner, double health, double damage) {
        entityData.set(OWNER, Optional.of(owner.getUUID()));
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(damage);
        setHealth(getMaxHealth());
        setCustomName(owner.getName());
    }

    public UUID ownerId() { return entityData.get(OWNER).orElse(null); }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(OWNER, Optional.empty());
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8));
    }

    @Override
    public boolean canAttack(LivingEntity e) {
        UUID owner = ownerId();
        if (owner == null || owner.equals(e.getUUID()) || e instanceof ArmorStand) return false;
        if (e instanceof ShadowClone c && owner.equals(c.ownerId())) return false;
        if (e instanceof TamableAnimal t && owner.equals(t.getOwnerUUID())) return false;
        return super.canAttack(e);
    }

    @Override
    public void aiStep() {
        updateSwingTime();
        super.aiStep();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        Player owner = ownerId() == null ? null : level().getPlayerByUUID(ownerId());
        if (owner == null || !owner.isAlive() || tickCount > LIFE) {
            vanish();
            return;
        }
        if (tickCount % 10 != 0) return;

        LivingEntity target = getTarget();
        LivingEntity struck = owner.getLastHurtMob();
        if (struck != null && struck.isAlive() && owner.tickCount - owner.getLastHurtMobTimestamp() < 100
                && canAttack(struck) && !(struck instanceof Player other && !owner.canHarmPlayer(other))) {
            setTarget(struck);
        } else if (target == null || !target.isAlive()) {
            setTarget(level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(16),
                            m -> m instanceof Enemy && m.isAlive() && canAttack(m) && hasLineOfSight(m))
                    .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null));
        }
        if (getTarget() == null) {
            double far = distanceToSqr(owner);
            if (far > 24 * 24) teleportTo(owner.getX(), owner.getY(), owner.getZ());
            else if (far > 4 * 4) getNavigation().moveTo(owner, 1.2);
        }
    }

    private void vanish() {
        if (level() instanceof ServerLevel level)
            level.sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), 20, 0.3, 0.6, 0.3, 0.02);
        discard();
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }
}
