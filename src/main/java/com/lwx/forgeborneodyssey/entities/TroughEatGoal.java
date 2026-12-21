package com.lwx.forgeborneodyssey.entities;

import com.lwx.forgeborneodyssey.blocks.WoodTroughBlock;
import com.lwx.forgeborneodyssey.blocks.WoodTroughBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.EnumSet;

/**
 * 圈养动物去木槽吃料：
 * 猪 / 牛（含哞菇）/ 羊 / 野牛，以及已驯服且未坐下、未发怒的狗。
 * <p>动物空闲时在 8 格内找离自己最近、有料的木槽，走到槽边相邻的可站格，
 * 低头吃 30 tick，从槽里拿走 1 份料（粉末粒子 + 咀嚼声），然后 2–4 分钟后再来。
 * 幼崽不来。</p>
 */
public class TroughEatGoal extends Goal {

    /** 水平搜索半径（格） */
    private static final int SEARCH_RADIUS = 8;
    /** 垂直搜索范围（±格），槽放在高台/屋下也能找到 */
    private static final int SEARCH_DY = 3;
    private static final int SEARCH_INTERVAL_TICKS = 20;
    /** 一次进食（低头咀嚼）时长 */
    private static final int EAT_TICKS = 30;
    /** 走过去超过这么久还没到就放弃这一顿 */
    private static final int APPROACH_TIMEOUT_TICKS = 160;
    /** 寻路停了但还够不着，最多在原地重算几次寻路 */
    private static final int STUCK_TICKS = 30;
    /** 走到槽边就算够得着：相邻格中心到槽中心的距离约 1.1 */
    private static final double REACH_SQR = 1.6D * 1.6D;
    /** 一顿吃完后的间隔：2–4 分钟 */
    private static final int MEAL_COOLDOWN_MIN = 2400;
    private static final int MEAL_COOLDOWN_MAX = 4800;
    /** 放弃一顿后多久再试 */
    private static final int GIVE_UP_COOLDOWN_TICKS = 100;

    private final Mob mob;

    private int nextSearchTick;
    private int nextMealTick;

    private BlockPos troughPos;
    private BlockPos standPos;

    private int eatTicks;
    private int approachTicks;
    private int idleTicks;
    private boolean eating;
    private boolean finished;

    public TroughEatGoal(Mob mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    // ------------------------------------------------------------------ 安装

    /** 哪些动物会到槽边吃料。 */
    public static boolean isFeeder(Mob mob) {
        return mob instanceof Pig || mob instanceof Cow || mob instanceof Sheep
                || mob instanceof Wolf || mob instanceof BisonEntity;
    }

    /** 给一只动物装上吃料 AI（只在服务端调用；已有就不重复装）。 */
    public static void install(Mob mob) {
        if (mob.level().isClientSide || !isFeeder(mob)) {
            return;
        }
        for (WrappedGoal wg : mob.goalSelector.getAvailableGoals()) {
            if (wg.getGoal() instanceof TroughEatGoal) {
                return;
            }
        }
        // 找一个没被占用的优先度（从 6 起），避免与同优先度的原版目标互相抢优先级顺序
        int priority = 6;
        while (priority < 20 && isPriorityTaken(mob, priority)) {
            priority++;
        }
        mob.goalSelector.addGoal(priority, new TroughEatGoal(mob));
    }

    private static boolean isPriorityTaken(Mob mob, int priority) {
        for (WrappedGoal wg : mob.goalSelector.getAvailableGoals()) {
            if (wg.getPriority() == priority) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ Goal

    private boolean eligible() {
        if (!this.mob.isAlive() || this.mob.isBaby()) {
            return false;
        }
        if (this.mob instanceof Wolf wolf) {
            return wolf.isTame() && !wolf.isOrderedToSit() && !wolf.isInSittingPose() && !wolf.isAngry();
        }
        return true;
    }

    @Override
    public boolean canUse() {
        if (this.mob.level().isClientSide || !this.eligible()) {
            return false;
        }
        if (this.mob.tickCount < this.nextMealTick || this.mob.tickCount < this.nextSearchTick) {
            return false;
        }
        // 不管成没成，20 tick 内最多扫一次
        this.nextSearchTick = this.mob.tickCount + SEARCH_INTERVAL_TICKS;
        return this.findTarget();
    }

    private boolean findTarget() {
        Level level = this.mob.level();
        BlockPos origin = this.mob.blockPosition();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        double best = Double.MAX_VALUE;
        BlockPos bestTrough = null;
        BlockPos bestStand = null;

        for (int dx = -SEARCH_RADIUS; dx <= SEARCH_RADIUS; dx++) {
            for (int dz = -SEARCH_RADIUS; dz <= SEARCH_RADIUS; dz++) {
                for (int dy = -SEARCH_DY; dy <= SEARCH_DY; dy++) {
                    cursor.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                    BlockState state = level.getBlockState(cursor);
                    if (!(state.getBlock() instanceof WoodTroughBlock)) {
                        continue;
                    }
                    if (!(level.getBlockEntity(cursor) instanceof WoodTroughBlockEntity trough)
                            || trough.getFeedCount() <= 0) {
                        continue;
                    }
                    double d = this.mob.distanceToSqr(cursor.getX() + 0.5D, cursor.getY() + 0.5D, cursor.getZ() + 0.5D);
                    if (d >= best) {
                        continue;
                    }
                    BlockPos stand = this.findStand(cursor);
                    if (stand == null) {
                        continue;
                    }
                    best = d;
                    bestTrough = cursor.immutable();
                    bestStand = stand;
                }
            }
        }

        if (bestTrough == null) {
            return false;
        }
        this.troughPos = bestTrough;
        this.standPos = bestStand;
        return true;
    }

    /** 槽四周（东西南北）找一个动物能站下的相邻格。 */
    private BlockPos findStand(BlockPos trough) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos stand = trough.relative(dir);
            if (this.isStandable(stand)) {
                return stand;
            }
        }
        return null;
    }

    private boolean isStandable(BlockPos pos) {
        Level level = this.mob.level();
        BlockState floor = level.getBlockState(pos.below());
        if (!floor.isFaceSturdy(level, pos.below(), Direction.UP)) {
            return false;
        }
        if (!level.getFluidState(pos).isEmpty() || !level.getFluidState(pos.above()).isEmpty()) {
            return false;
        }
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty();
    }

    @Override
    public void start() {
        this.eatTicks = 0;
        this.approachTicks = 0;
        this.idleTicks = 0;
        this.eating = false;
        this.finished = false;
        this.moveToStand();
    }

    private void moveToStand() {
        if (this.standPos == null) {
            return;
        }
        this.mob.getNavigation().moveTo(
                this.standPos.getX() + 0.5D,
                this.standPos.getY(),
                this.standPos.getZ() + 0.5D,
                1.0D);
    }

    @Override
    public boolean canContinueToUse() {
        if (this.finished || !this.eligible()) {
            return false;
        }
        return this.troughEntity() != null;
    }

    private WoodTroughBlockEntity troughEntity() {
        if (this.troughPos == null) {
            return null;
        }
        Level level = this.mob.level();
        if (!(level.getBlockState(this.troughPos).getBlock() instanceof WoodTroughBlock)) {
            return null;
        }
        if (level.getBlockEntity(this.troughPos) instanceof WoodTroughBlockEntity trough
                && !trough.isEmpty() && trough.getFeedCount() > 0) {
            return trough;
        }
        return null;
    }

    @Override
    public void tick() {
        WoodTroughBlockEntity trough = this.troughEntity();
        if (trough == null) {
            this.finished = true;
            return;
        }

        double tx = this.troughPos.getX() + 0.5D;
        double ty = this.troughPos.getY() + 0.45D;
        double tz = this.troughPos.getZ() + 0.5D;
        double distSqr = this.mob.distanceToSqr(tx, ty, tz);

        if (!this.eating) {
            this.approachTicks++;
            this.mob.getLookControl().setLookAt(tx, ty + 0.15D, tz);

            if (distSqr <= REACH_SQR) {
                this.eating = true;
                this.eatTicks = 0;
                this.idleTicks = 0;
                this.mob.getNavigation().stop();
                return;
            }
            if (this.approachTicks > APPROACH_TIMEOUT_TICKS) {
                this.giveUp();
                return;
            }
            if (this.mob.getNavigation().isDone()) {
                this.idleTicks++;
                if (this.idleTicks >= STUCK_TICKS) {
                    this.giveUp();
                    return;
                }
                if (this.idleTicks == 1 || this.idleTicks % 10 == 0) {
                    this.moveToStand();
                }
            } else {
                this.idleTicks = 0;
            }
            return;
        }

        // ---- 低头吃 ----
        this.eatTicks++;
        this.mob.getNavigation().stop();
        this.mob.getLookControl().setLookAt(tx, ty, tz);

        if (distSqr > REACH_SQR * 1.44D) {
            // 被别的动物挤开了：重新走过去，不消耗料
            this.eating = false;
            this.approachTicks = 0;
            this.idleTicks = 0;
            this.moveToStand();
            return;
        }

        if (this.eatTicks % 5 == 0) {
            this.chew(trough.getFeed());
        }

        if (this.eatTicks >= EAT_TICKS) {
            ItemStack eaten = trough.takeOne();
            if (!eaten.isEmpty()) {
                this.spawnCrumbs(eaten, 12, 0.06D);
                this.mob.playSound(SoundEvents.GENERIC_EAT, 0.6F,
                        0.85F + this.mob.getRandom().nextFloat() * 0.3F);
            }
            this.finishMeal();
        }
    }

    private void chew(ItemStack feed) {
        if (feed.isEmpty()) {
            return;
        }
        // 每 5 tick 掉一小撮碎屑，30 tick 的咀嚼过程共 6 次
        this.spawnCrumbs(feed, 6, 0.045D);
        if (this.eatTicks % 10 == 0) {
            this.mob.playSound(SoundEvents.GENERIC_EAT, 0.35F,
                    0.9F + this.mob.getRandom().nextFloat() * 0.3F);
        }
    }

    /**
     * 在槽面靠动物这一侧撒一把料屑（粒子直接采样料的物品贴图），
     * 给一点向上的初速度，让碎屑从槽口飞溅起来再落下。
     */
    private void spawnCrumbs(ItemStack feed, int count, double speed) {
        if (feed.isEmpty() || !(this.mob.level() instanceof ServerLevel server) || this.troughPos == null) {
            return;
        }
        double cx = this.troughPos.getX() + 0.5D;
        double cy = this.troughPos.getY() + 0.47D;
        double cz = this.troughPos.getZ() + 0.5D;
        // 动物在槽的哪一侧：粒子从那一侧的槽口边缘冒出
        double dx = this.mob.getX() - cx;
        double dz = this.mob.getZ() - cz;
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len > 1.0E-4D) {
            cx += dx / len * 0.22D;
            cz += dz / len * 0.22D;
        }
        server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, feed),
                cx, cy, cz, count, 0.16D, 0.05D, 0.16D, speed);
    }

    private void giveUp() {
        this.finished = true;
        this.nextSearchTick = this.mob.tickCount + GIVE_UP_COOLDOWN_TICKS;
    }

    private void finishMeal() {
        this.finished = true;
        int cooldown = MEAL_COOLDOWN_MIN + this.mob.getRandom().nextInt(MEAL_COOLDOWN_MAX - MEAL_COOLDOWN_MIN + 1);
        this.nextMealTick = this.mob.tickCount + cooldown;
    }

    @Override
    public void stop() {
        this.mob.getNavigation().stop();
        this.eating = false;
        this.troughPos = null;
        this.standPos = null;
    }
}
