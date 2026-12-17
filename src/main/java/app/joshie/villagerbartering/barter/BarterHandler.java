package app.joshie.villagerbartering.barter;

import app.joshie.villagerbartering.VBAttachments;
import app.joshie.villagerbartering.VBConfig;
import app.joshie.villagerbartering.VBTags;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerDataHolder;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jetbrains.annotations.Nullable;

public final class BarterHandler {
    private static final int SCAN_INTERVAL_TICKS = 10;
    private static final double SCAN_RANGE_HORIZONTAL = 1.25D;
    private static final double SCAN_RANGE_VERTICAL = 1.0D;
    private static final int XP_MAX_PER_BARTER = 20;
    private static final double SHOWCASE_RANGE_SQR = 5.0D * 5.0D;
    private static final int SHOWCASE_SWAP_TICKS = 40;
    private static final int GLANCE_TICKS = 12;

    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Mob mob) || !mob.getType().is(VBTags.BARTERERS)) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (stack.getItem() instanceof SpawnEggItem || stack.is(Items.NAME_TAG) || stack.is(Items.LEAD)) {
            return;
        }

        event.setCanceled(true);

        boolean emerald = stack.is(Items.EMERALD);
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) {
            boolean plausible = emerald && !clientVisiblyRefuses(mob);
            event.setCancellationResult(plausible ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
            return;
        }
        if (!emerald) {
            event.setCancellationResult(InteractionResult.CONSUME);
            return;
        }

        VBAttachments.BarterState state = mob.getData(VBAttachments.BARTER_STATE);
        if (state.inspectUntil != 0) {
            event.setCancellationResult(InteractionResult.CONSUME);
            return;
        }
        PoolResolver.Gate gate = PoolResolver.gate(mob, serverLevel);
        if (gate == PoolResolver.Gate.REFUSE) {
            event.setCancellationResult(InteractionResult.CONSUME);
            return;
        }

        Player player = event.getEntity();
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        int cost = VBConfig.BARTER_COST.get();
        int bank = mob.getData(VBAttachments.EMERALD_BANK) + 1;
        mob.setData(VBAttachments.EMERALD_BANK, bank);
        pickupFeedback(serverLevel, mob, state, bank, cost);
        if (bank >= cost) {
            beginInspect(serverLevel, mob, state, player);
        }
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!mob.isAlive() || !mob.getType().is(VBTags.BARTERERS)) {
            return;
        }

        VBAttachments.BarterState state = mob.getData(VBAttachments.BARTER_STATE);
        if (state.inspectUntil != 0) {
            tickInspect(serverLevel, mob, state);
            return;
        }

        boolean scanTick = (mob.tickCount + mob.getId()) % SCAN_INTERVAL_TICKS == 0;
        PoolResolver.Gate gate = scanTick ? PoolResolver.gate(mob, serverLevel) : null;
        if (scanTick && gate != PoolResolver.Gate.REFUSE) {
            scanForEmeralds(serverLevel, mob, state, gate);
            if (state.inspectUntil != 0) {
                return;
            }
        }
        if (state.glanceUntil > serverLevel.getGameTime()) {
            tickGlance(mob);
            return;
        }
        tickShowcase(serverLevel, mob, state, gate, scanTick);
    }

    private static void scanForEmeralds(ServerLevel level, Mob mob, VBAttachments.BarterState state, PoolResolver.Gate gate) {
        int cost = VBConfig.BARTER_COST.get();
        int bank = mob.getData(VBAttachments.EMERALD_BANK);
        if (bank >= cost) {
            beginInspect(level, mob, state, null);
            return;
        }

        List<ItemEntity> nearby = level.getEntitiesOfClass(ItemEntity.class,
                mob.getBoundingBox().inflate(SCAN_RANGE_HORIZONTAL, SCAN_RANGE_VERTICAL, SCAN_RANGE_HORIZONTAL),
                item -> item.isAlive() && !item.hasPickUpDelay() && item.getItem().is(Items.EMERALD));
        for (ItemEntity itemEntity : nearby) {
            int count = itemEntity.getItem().getCount();
            int skim = Math.min(count, cost - bank);
            if (skim <= 0) {
                continue;
            }

            mob.take(itemEntity, skim);
            ItemStack remaining = itemEntity.getItem();
            remaining.shrink(skim);
            if (remaining.isEmpty()) {
                itemEntity.discard();
            } else {
                itemEntity.setItem(remaining.copy());
            }

            bank += skim;
            mob.setData(VBAttachments.EMERALD_BANK, bank);
            pickupFeedback(level, mob, state, bank, cost);
            if (bank >= cost) {
                Player payer = itemEntity.getOwner() instanceof Player owner ? owner : null;
                beginInspect(level, mob, state, payer);
                return;
            }
        }
    }

    private static void beginInspect(ServerLevel level, Mob mob, VBAttachments.BarterState state, @Nullable Player payer) {
        state.payer = payer != null ? payer.getUUID() : null;
        int cooldown = VBConfig.BARTER_COOLDOWN_TICKS.get();
        if (cooldown <= 0) {
            state.inspectUntil = level.getGameTime();
            finishBarter(level, mob, state);
            return;
        }
        state.inspectUntil = level.getGameTime() + cooldown;
        state.display = new ItemStack(Items.EMERALD, Math.min(VBConfig.BARTER_COST.get(), 64));
        mob.getNavigation().stop();
        level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.VILLAGER_TRADE, SoundSource.NEUTRAL, 1.0F, 1.0F);
    }

    private static void tickInspect(ServerLevel level, Mob mob, VBAttachments.BarterState state) {
        if (!mob.isAggressive() && !mob.isUsingItem()) {
            mob.setItemSlot(EquipmentSlot.MAINHAND, state.display);
            mob.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
            eraseMemory(mob, MemoryModuleType.WALK_TARGET);
            eraseMemory(mob, MemoryModuleType.LOOK_TARGET);
            lookDown(mob);
        }
        if (level.getGameTime() >= state.inspectUntil) {
            finishBarter(level, mob, state);
        }
    }

    private static void tickGlance(Mob mob) {
        if (mob.isAggressive() || mob.isUsingItem()) {
            return;
        }
        int bank = mob.getData(VBAttachments.EMERALD_BANK);
        if (bank <= 0) {
            return;
        }
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.EMERALD, Math.min(bank, 64)));
        mob.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        eraseMemory(mob, MemoryModuleType.LOOK_TARGET);
        lookDown(mob);
    }

    private static void lookDown(Mob mob) {
        Vec3 forward = Vec3.directionFromRotation(0.0F, mob.getYRot());
        mob.getLookControl().setLookAt(mob.getX() + forward.x * 0.5D, mob.getEyeY() - 1.2D, mob.getZ() + forward.z * 0.5D);
    }

    private static void finishBarter(ServerLevel level, Mob mob, VBAttachments.BarterState state) {
        int cost = VBConfig.BARTER_COST.get();
        int bank = mob.getData(VBAttachments.EMERALD_BANK);
        mob.setData(VBAttachments.EMERALD_BANK, Math.max(0, bank - cost));

        Player payer = state.payer != null ? level.getPlayerByUUID(state.payer) : null;
        state.inspectUntil = 0;
        state.glanceUntil = 0;
        state.payer = null;
        state.display = ItemStack.EMPTY;
        if (!mob.isAggressive()) {
            mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }

        PoolResolver.Gate gate = PoolResolver.gate(mob, level);
        if (gate == PoolResolver.Gate.NITWIT_SINK) {
            return;
        }
        if (gate != PoolResolver.Gate.BARTER) {
            return;
        }
        if (payer != null && !ThiefHook.canBarter(mob, payer)) {
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, mob.getX(), mob.getEyeY(), mob.getZ(), 6, 0.3D, 0.3D, 0.3D, 0.02D);
            level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 1.0F, 1.0F);
            return;
        }
        barterOnce(level, mob, payer);
    }

    private static void barterOnce(ServerLevel level, Mob mob, @Nullable Player payer) {
        LootTable table = PoolResolver.resolveTable(mob, level);
        if (table == null) {
            return;
        }
        LootContext context = lootContext(level, mob);
        BarterSampler.Pick pick = BarterSampler.pick(table, context, villagerLevel(mob));
        if (pick == null) {
            return;
        }
        List<ItemStack> stacks = new ArrayList<>();
        pick.entry().createItemStack(stacks::add, context);

        Vec3 throwTarget = payer != null ? payer.position() : mob.position().add(mob.getLookAngle().scale(2.0D));
        boolean dropped = false;
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) {
                BehaviorUtils.throwItem(mob, stack, throwTarget);
                dropped = true;
            }
        }
        if (dropped) {
            level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0F, 1.0F);
            if (mob instanceof Villager villager) {
                awardXp(level, villager, pick);
            }
        }
    }

    private static void tickShowcase(ServerLevel level, Mob mob, VBAttachments.BarterState state, @Nullable PoolResolver.Gate gate, boolean scanTick) {
        if (mob.isAggressive() || mob.isUsingItem()) {
            return;
        }
        if (scanTick) {
            if (gate == PoolResolver.Gate.BARTER && findEmeraldWatcher(level, mob) != null) {
                long now = level.getGameTime();
                if (state.display.isEmpty() || now >= state.nextShowcaseSwap) {
                    state.display = sampleShowcaseStack(level, mob);
                    state.nextShowcaseSwap = now + SHOWCASE_SWAP_TICKS;
                }
            } else {
                state.display = ItemStack.EMPTY;
            }
        }
        if (!state.display.isEmpty()) {
            mob.setItemSlot(EquipmentSlot.MAINHAND, state.display);
            mob.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        } else if (!mob.getMainHandItem().isEmpty()) {
            mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
    }

    @Nullable
    private static Player findEmeraldWatcher(ServerLevel level, Mob mob) {
        Player watcher = null;
        double best = SHOWCASE_RANGE_SQR;
        for (Player player : level.players()) {
            if (player.isSpectator() || !player.isHolding(Items.EMERALD)) {
                continue;
            }
            double distance = player.distanceToSqr(mob);
            if (distance < best) {
                best = distance;
                watcher = player;
            }
        }
        return watcher;
    }

    private static ItemStack sampleShowcaseStack(ServerLevel level, Mob mob) {
        LootTable table = PoolResolver.resolveTable(mob, level);
        if (table == null) {
            return ItemStack.EMPTY;
        }
        LootContext context = lootContext(level, mob);
        BarterSampler.Pick pick = BarterSampler.pick(table, context, villagerLevel(mob));
        if (pick == null) {
            return ItemStack.EMPTY;
        }
        List<ItemStack> stacks = new ArrayList<>();
        pick.entry().createItemStack(stacks::add, context);
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private static LootContext lootContext(ServerLevel level, Mob mob) {
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, mob)
                .create(LootContextParamSets.PIGLIN_BARTER);
        return new LootContext.Builder(params).create(Optional.empty());
    }

    private static int villagerLevel(Mob mob) {
        return mob instanceof VillagerDataHolder holder ? holder.getVillagerData().getLevel() : 1;
    }

    private static void eraseMemory(Mob mob, MemoryModuleType<?> type) {
        if (mob.getBrain().checkMemory(type, MemoryStatus.REGISTERED)) {
            mob.getBrain().eraseMemory(type);
        }
    }

    private static void awardXp(ServerLevel level, Villager villager, BarterSampler.Pick pick) {
        double averageWeight = pick.totalAuthoredWeight() / (double) pick.entryCount();
        double rarity = averageWeight / pick.authoredWeight();
        int xp = Mth.clamp((int) Math.round(2.0D * Math.sqrt(rarity)), 1, XP_MAX_PER_BARTER);

        villager.setVillagerXp(villager.getVillagerXp() + xp);
        int currentLevel = villager.getVillagerData().getLevel();
        while (VillagerData.canLevelUp(currentLevel) && villager.getVillagerXp() >= VillagerData.getMaxXpPerLevel(currentLevel)) {
            currentLevel++;
            villager.setVillagerData(villager.getVillagerData().setLevel(currentLevel));
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, villager.getX(), villager.getEyeY(), villager.getZ(), 12, 0.5D, 0.5D, 0.5D, 0.1D);
            level.playSound(null, villager.getX(), villager.getY(), villager.getZ(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1.0F, 1.0F);
        }
    }

    private static void pickupFeedback(ServerLevel level, Mob mob, VBAttachments.BarterState state, int banked, int cost) {
        if (banked < cost) {
            state.glanceUntil = level.getGameTime() + GLANCE_TICKS;
        }
        float progress = Math.min(1.0F, banked / (float) cost);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, mob.getX(), mob.getEyeY(), mob.getZ(), 2 + (int) (4 * progress), 0.3D, 0.3D, 0.3D, 0.02D);
        level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.4F, 0.6F + 0.8F * progress);
    }

    private static boolean clientVisiblyRefuses(Mob mob) {
        if (mob.isBaby()) {
            return true;
        }
        return mob instanceof VillagerDataHolder holder && holder.getVillagerData().getProfession() == VillagerProfession.NONE;
    }

    private BarterHandler() {}
}
