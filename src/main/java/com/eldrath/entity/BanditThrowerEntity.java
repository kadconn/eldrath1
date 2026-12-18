package com.eldrath.entity;

import com.eldrath.registry.ModItems;
import com.eldrath.registry.ModSounds;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.world.World;

import java.util.EnumSet;

/** Bandido Lançador: arremessa adagas envenenadas, recua de perto e solta uma bomba de fumaça quando ferido. */
public class BanditThrowerEntity extends EldrathMob {
    private boolean smoked;

    public BanditThrowerEntity(EntityType<? extends BanditThrowerEntity> type, World world) {
        super(type, world, 26, 10);
        setSounds(ModSounds.BANDIT_THROWER_AMBIENT, ModSounds.BANDIT_THROWER_HURT, ModSounds.BANDIT_THROWER_DEATH, null);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 30)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 3)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.28)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 30);
    }

    @Override
    protected void initGoals() {
        this.goalSelector.add(0, new SwimGoal(this));
        this.goalSelector.add(1, new FleeEntityGoal<>(this, PlayerEntity.class, 4.5f, 1.0, 1.3));
        this.goalSelector.add(2, new ThrowGoal(this));
        this.goalSelector.add(5, new WanderAroundFarGoal(this, 0.8));
        this.goalSelector.add(6, new LookAtEntityGoal(this, PlayerEntity.class, 10f));
        this.goalSelector.add(6, new LookAroundGoal(this));
        this.targetSelector.add(1, new RevengeGoal(this));
        this.targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
    }

    public void throwKnifeAt(LivingEntity target) {
        ThrownKnifeEntity knife = new ThrownKnifeEntity(this.getWorld(), this).damage(4.5f, true);
        knife.setItem(new ItemStack(ModItems.THROWING_KNIFE));
        double dx = target.getX() - this.getX();
        double dy = target.getBodyY(0.4) - knife.getY();
        double dz = target.getZ() - this.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        knife.setVelocity(dx, dy + dist * 0.15, dz, 1.6f, 4f);
        this.playSound(ModSounds.BANDIT_THROWER_THROW, 1f, 1f);
        this.startAttackAnim(8);
        this.getWorld().spawnEntity(knife);
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        boolean r = super.damage(source, amount);
        if (r && !this.getWorld().isClient && !smoked && this.isAlive() && this.getHealth() < this.getMaxHealth() * 0.4f) {
            smoked = true;
            this.playSound(ModSounds.BANDIT_THROWER_SMOKE, 1.2f, 1f);
            particles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 60, 1.2, 0.02);
            for (PlayerEntity p : playersNear(5)) p.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 70, 0));
            this.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, 120, 0));
            this.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 160, 1));
        }
        return r;
    }

    @Override public void writeCustomDataToNbt(NbtCompound nbt) { super.writeCustomDataToNbt(nbt); nbt.putBoolean("Smoked", smoked); }
    @Override public void readCustomDataFromNbt(NbtCompound nbt) { super.readCustomDataFromNbt(nbt); smoked = nbt.getBoolean("Smoked"); }

    /** Mantém distância e arremessa adagas a cada ~1,6s quando enxerga o alvo. */
    static class ThrowGoal extends Goal {
        private final BanditThrowerEntity m;
        private int cd = 20;
        ThrowGoal(BanditThrowerEntity m) { this.m = m; setControls(EnumSet.of(Control.MOVE, Control.LOOK)); }
        @Override public boolean canStart() { LivingEntity t = m.getTarget(); return t != null && t.isAlive(); }
        @Override public boolean shouldContinue() { return canStart(); }
        @Override public void tick() {
            LivingEntity t = m.getTarget();
            if (t == null) return;
            m.getLookControl().lookAt(t, 30f, 30f);
            double d2 = m.squaredDistanceTo(t);
            boolean sees = m.getVisibilityCache().canSee(t);
            if (d2 > 13 * 13 || !sees) m.getNavigation().startMovingTo(t, 1.0);
            else m.getNavigation().stop();
            if (cd > 0) cd--;
            if (cd <= 0 && sees && d2 < 16 * 16) {
                m.throwKnifeAt(t);
                cd = 32;
            }
        }
    }
}
