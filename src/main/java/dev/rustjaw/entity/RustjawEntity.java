package dev.rustjaw.entity;

import dev.rustjaw.network.RustjawNetwork;
import dev.rustjaw.registry.RustjawSounds;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Rustjaw: a decayed stag-mascot animatronic.
 *
 * <ul>
 *   <li><b>Stalk</b> (far away): it only moves while nobody is looking at it and
 *       occasionally relocates somewhere behind its target, out of sight.</li>
 *   <li><b>Chase</b> (close, or when hurt): sprints at the target, jaw clacking,
 *       and ignores being watched.</li>
 *   <li><b>Catch</b>: a hit triggers the on-screen jumpscare, a blackout, and
 *       then it vanishes back into the dark to start stalking again.</li>
 * </ul>
 */
public class RustjawEntity extends Monster {
	private static final EntityDataAccessor<Boolean> DATA_CHASING = SynchedEntityData.defineId(RustjawEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DATA_FROZEN = SynchedEntityData.defineId(RustjawEntity.class, EntityDataSerializers.BOOLEAN);

	private static final double STALK_SPEED = 1.15;
	private static final double RUSH_SPEED = 1.45;
	private static final double CHASE_SPEED = 1.38;
	private static final double CHASE_START_DISTANCE = 10.0;
	private static final double CHASE_STOP_DISTANCE = 26.0;
	private static final int JUMPSCARE_COOLDOWN_TICKS = 200;
	private static final byte EVENT_ATTACK = 4;

	/** Per-player jumpscare cooldown (game time of the last scare). */
	private static final Map<UUID, Long> LAST_SCARE = new HashMap<>();

	private int attackCooldown;
	private int retreatTicks;
	private int teleportCooldown = 160;
	private int clackTimer;
	private int repathTimer;
	private int clientAttackAnim;

	public RustjawEntity(EntityType<? extends RustjawEntity> type, Level level) {
		super(type, level);
		this.xpReward = 30;
		this.setPersistenceRequired();
		this.getNavigation().setCanOpenDoors(true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
			.add(Attributes.MAX_HEALTH, 120.0)
			.add(Attributes.MOVEMENT_SPEED, 0.25)
			.add(Attributes.ATTACK_DAMAGE, 7.0)
			.add(Attributes.ARMOR, 10.0)
			.add(Attributes.KNOCKBACK_RESISTANCE, 0.9)
			.add(Attributes.FOLLOW_RANGE, 64.0)
			.add(Attributes.STEP_HEIGHT, 1.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_CHASING, false);
		builder.define(DATA_FROZEN, false);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new OpenDoorGoal(this, true));
		this.goalSelector.addGoal(2, new HuntGoal());
		this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8));
		this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 24.0F));
		this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
	}

	// ------------------------------------------------------------------ state

	public boolean isChasing() {
		return this.entityData.get(DATA_CHASING);
	}

	public boolean isFrozen() {
		return this.entityData.get(DATA_FROZEN);
	}

	private void setChasing(boolean chasing) {
		this.entityData.set(DATA_CHASING, chasing);
	}

	private void setFrozen(boolean frozen) {
		this.entityData.set(DATA_FROZEN, frozen);
	}

	/** 0..1 progress of the two-armed slam, client side. */
	public float getSlamProgress(float partialTicks) {
		return this.clientAttackAnim <= 0 ? 0.0F : (this.clientAttackAnim - partialTicks) / 10.0F;
	}

	/** True when there is a solid block right above its head (it hunches to fit). */
	public boolean isUnderLowCeiling() {
		BlockPos above = this.blockPosition().above(2);
		return !this.level().getBlockState(above).getCollisionShape(this.level(), above).isEmpty();
	}

	// ------------------------------------------------------------------ ticking

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			if (this.clientAttackAnim > 0) {
				this.clientAttackAnim--;
			}
			if (this.isChasing() && this.random.nextInt(4) == 0) {
				this.level().addParticle(ParticleTypes.SMOKE, this.getRandomX(0.4), this.getY() + 2.0, this.getRandomZ(0.4), 0.0, 0.02, 0.0);
			}
		}
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_ATTACK) {
			this.clientAttackAnim = 10;
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		level.broadcastEntityEvent(this, EVENT_ATTACK);
		boolean hit = super.doHurtTarget(level, target);
		if (hit && target instanceof ServerPlayer player) {
			long now = level.getGameTime();
			Long last = LAST_SCARE.get(player.getUUID());
			if (last == null || now - last >= JUMPSCARE_COOLDOWN_TICKS || now < last) {
				LAST_SCARE.put(player.getUUID(), now);
				scare(player);
				// vanish back into the dark once the scare lands
				this.retreatTicks = 260;
				this.setChasing(false);
				if (!this.teleportNear(level, player, 20.0, 30.0, true)) {
					this.teleportNear(level, player, 14.0, 22.0, false);
				}
			}
		}
		return hit;
	}

	/** Jumpscare + blackout for one player. */
	public static void scare(ServerPlayer player) {
		RustjawNetwork.sendJumpscare(player, 1);
		player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 140, 0, false, false));
		player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false));
		player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2, false, false));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), RustjawSounds.JAW_CLACK, SoundSource.HOSTILE, 1.0F, 0.6F);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt && source.getEntity() instanceof Player) {
			this.retreatTicks = 0;
			if (!this.isChasing()) {
				this.startChase(level);
			}
		}
		return hurt;
	}

	private void startChase(ServerLevel level) {
		this.setChasing(true);
		this.setFrozen(false);
		level.playSound(null, this.getX(), this.getY(), this.getZ(), RustjawSounds.STINGER, SoundSource.HOSTILE, 1.6F, 1.0F);
	}

	// ------------------------------------------------------------------ perception

	/** Is the given player looking roughly at us (on screen, unobstructed)? */
	public boolean isSeenBy(Player player) {
		if (player.isSpectator() || !player.isAlive() || player.distanceToSqr(this) > 64.0 * 64.0) {
			return false;
		}
		return this.isLookingAtMe(player, 0.45, false, true, this.getEyeY(), this.getY() + 1.0, this.getY() + 0.3);
	}

	private boolean isObservedByAnyPlayer(ServerLevel level) {
		for (ServerPlayer player : level.players()) {
			if (this.isSeenBy(player)) {
				return true;
			}
		}
		return false;
	}

	private static boolean isPositionWatched(ServerLevel level, Vec3 pos) {
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator() || player.distanceToSqr(pos) > 64.0 * 64.0) {
				continue;
			}
			Vec3 eye = player.getEyePosition();
			Vec3 target = pos.add(0.0, 1.0, 0.0);
			Vec3 dir = target.subtract(eye).normalize();
			if (player.getViewVector(1.0F).dot(dir) < 0.45) {
				continue;
			}
			HitResult hit = level.clip(new ClipContext(eye, target, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
			if (hit.getType() == HitResult.Type.MISS) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Teleports to a standable spot {@code min..max} blocks behind {@code target}.
	 * With {@code hidden}, the spot must not be in any player's view.
	 */
	public boolean teleportNear(ServerLevel level, LivingEntity target, double min, double max, boolean hidden) {
		for (int attempt = 0; attempt < 32; attempt++) {
			float yaw = target.getYRot() + 180.0F + (this.random.nextFloat() - 0.5F) * 150.0F;
			double dist = min + this.random.nextDouble() * (max - min);
			double x = target.getX() - Mth.sin(yaw * Mth.DEG_TO_RAD) * dist;
			double z = target.getZ() + Mth.cos(yaw * Mth.DEG_TO_RAD) * dist;
			Vec3 spot = findStandable(level, x, target.getBlockY(), z);
			if (spot == null || (hidden && isPositionWatched(level, spot))) {
				continue;
			}
			level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 1.0, this.getZ(), 12, 0.3, 0.8, 0.3, 0.01);
			this.teleportTo(spot.x, spot.y, spot.z);
			this.getNavigation().stop();
			return true;
		}
		return false;
	}

	private @Nullable Vec3 findStandable(ServerLevel level, double x, int baseY, double z) {
		for (int dy = 8; dy >= -10; dy--) {
			BlockPos pos = BlockPos.containing(x, baseY + dy, z);
			BlockPos below = pos.below();
			BlockState floor = level.getBlockState(below);
			if (!floor.isFaceSturdy(level, below, Direction.UP)) {
				continue;
			}
			Vec3 feet = new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
			AABB box = this.getType().getDimensions().makeBoundingBox(feet.x, feet.y, feet.z);
			if (level.noCollision(this, box) && !level.containsAnyLiquid(box)) {
				return feet;
			}
		}
		return null;
	}

	// ------------------------------------------------------------------ misc behaviour

	@Override
	public boolean removeWhenFarAway(double distSqr) {
		return false;
	}

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return this.isFrozen() ? null : RustjawSounds.SERVO;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 140;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return RustjawSounds.HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return RustjawSounds.DEATH;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState blockState) {
		this.playSound(RustjawSounds.FOOTSTEP, 0.9F, 0.85F + this.random.nextFloat() * 0.2F);
	}

	@Override
	protected float getSoundVolume() {
		return 1.4F;
	}

	// ------------------------------------------------------------------ AI

	/** Stalk while far / unobserved, chase when close. Holds MOVE + LOOK so nothing else moves it. */
	private class HuntGoal extends Goal {
		HuntGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
		}

		private @Nullable LivingEntity validTarget() {
			LivingEntity target = RustjawEntity.this.getTarget();
			if (target == null || !target.isAlive() || !RustjawEntity.this.canAttack(target)) {
				return null;
			}
			if (target instanceof Player p && (p.isCreative() || p.isSpectator())) {
				return null;
			}
			return target;
		}

		@Override
		public boolean canUse() {
			return this.validTarget() != null;
		}

		@Override
		public boolean canContinueToUse() {
			return this.validTarget() != null;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void stop() {
			RustjawEntity self = RustjawEntity.this;
			self.setChasing(false);
			self.setFrozen(false);
			self.getNavigation().stop();
		}

		@Override
		public void tick() {
			RustjawEntity self = RustjawEntity.this;
			LivingEntity target = this.validTarget();
			if (target == null || !(self.level() instanceof ServerLevel level)) {
				return;
			}
			double dist = self.distanceTo(target);
			if (self.retreatTicks > 0) {
				self.retreatTicks--;
			}
			if (self.attackCooldown > 0) {
				self.attackCooldown--;
			}

			if (!self.isChasing() && self.retreatTicks <= 0 && dist < CHASE_START_DISTANCE) {
				self.startChase(level);
			} else if (self.isChasing() && dist > CHASE_STOP_DISTANCE) {
				self.setChasing(false);
			}

			if (self.isChasing()) {
				this.chase(level, target);
			} else {
				this.stalk(level, target, dist);
			}
		}

		private void chase(ServerLevel level, LivingEntity target) {
			RustjawEntity self = RustjawEntity.this;
			self.setFrozen(false);
			self.getLookControl().setLookAt(target, 30.0F, 30.0F);
			if (--self.repathTimer <= 0) {
				self.getNavigation().moveTo(target, CHASE_SPEED);
				self.repathTimer = 4 + self.random.nextInt(4);
			}
			if (--self.clackTimer <= 0) {
				self.playSound(RustjawSounds.JAW_CLACK, 1.0F, 0.8F + self.random.nextFloat() * 0.3F);
				self.clackTimer = 10 + self.random.nextInt(12);
			}
			if (self.attackCooldown <= 0 && self.isWithinMeleeAttackRange(target) && self.getSensing().hasLineOfSight(target)) {
				self.doHurtTarget(level, target);
				self.attackCooldown = 20;
			}
		}

		private void stalk(ServerLevel level, LivingEntity target, double dist) {
			RustjawEntity self = RustjawEntity.this;
			if (self.isObservedByAnyPlayer(level)) {
				// Frozen like a statue while watched; the head creeps round to stare back.
				if (!self.isFrozen()) {
					self.setFrozen(true);
					self.getNavigation().stop();
				}
				self.setDeltaMovement(0.0, self.getDeltaMovement().y, 0.0);
				self.getLookControl().setLookAt(target, 2.0F, 2.0F);
				return;
			}
			if (self.isFrozen()) {
				self.setFrozen(false);
				if (self.random.nextInt(3) == 0) {
					self.playSound(RustjawSounds.SERVO, 1.2F, 0.7F + self.random.nextFloat() * 0.2F);
				}
			}
			if (--self.repathTimer <= 0) {
				self.getNavigation().moveTo(target, dist > 18.0 ? RUSH_SPEED : STALK_SPEED);
				self.repathTimer = 8;
			}
			self.getLookControl().setLookAt(target, 10.0F, 10.0F);
			if (--self.teleportCooldown <= 0) {
				if (dist > 18.0) {
					// relocate somewhere behind the player, out of sight
					self.teleportNear(level, target, 9.0, 15.0, true);
				}
				self.teleportCooldown = 220 + self.random.nextInt(260);
			}
		}
	}
}
