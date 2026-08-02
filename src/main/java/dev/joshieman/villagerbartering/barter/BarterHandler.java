package dev.joshieman.villagerbartering.barter;

import dev.joshieman.villagerbartering.VBAttachments;
import dev.joshieman.villagerbartering.VBConfig;
import dev.joshieman.villagerbartering.VBTags;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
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

        PoolResolver.Gate gate = PoolResolver.gate(mob, serverLevel);
        if (gate == PoolResolver.Gate.REFUSE) {
            event.setCancellationResult(InteractionResult.CONSUME);
            return;
        }

        Player player = event.getEntity();
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        int bank = mob.getData(VBAttachments.EMERALD_BANK) + 1;
        mob.setData(VBAttachments.EMERALD_BANK, bank);
        pickupFeedback(serverLevel, mob, bank, VBConfig.BARTER_COST.get());
        payOut(serverLevel, mob, gate, player);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!mob.isAlive() || !mob.getType().is(VBTags.BARTERERS)) {
            return;
        }
        if ((mob.tickCount + mob.getId()) % SCAN_INTERVAL_TICKS != 0) {
            return;
        }
        PoolResolver.Gate gate = PoolResolver.gate(mob, serverLevel);
        if (gate != PoolResolver.Gate.REFUSE) {
            scanForEmeralds(serverLevel, mob, gate);
        }
    }

    private static void scanForEmeralds(ServerLevel level, Mob mob, PoolResolver.Gate gate) {
        int cost = VBConfig.BARTER_COST.get();
        List<ItemEntity> nearby = level.getEntitiesOfClass(ItemEntity.class,
                mob.getBoundingBox().inflate(SCAN_RANGE_HORIZONTAL, SCAN_RANGE_VERTICAL, SCAN_RANGE_HORIZONTAL),
                item -> item.isAlive() && !item.hasPickUpDelay() && item.getItem().is(Items.EMERALD));
        for (ItemEntity itemEntity : nearby) {
            int bank = mob.getData(VBAttachments.EMERALD_BANK);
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
            pickupFeedback(level, mob, bank, cost);
            Player payer = itemEntity.getOwner() instanceof Player owner ? owner : null;
            payOut(level, mob, gate, payer);
        }
    }

    private static void payOut(ServerLevel level, Mob mob, PoolResolver.Gate gate, @Nullable Player payer) {
        int cost = VBConfig.BARTER_COST.get();
        int bank = mob.getData(VBAttachments.EMERALD_BANK);
        while (bank >= cost) {
            bank -= cost;
            mob.setData(VBAttachments.EMERALD_BANK, bank);
            if (gate == PoolResolver.Gate.BARTER) {
                barterOnce(level, mob, payer);
            }
        }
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

    private static LootContext lootContext(ServerLevel level, Mob mob) {
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, mob)
                .create(LootContextParamSets.PIGLIN_BARTER);
        return new LootContext.Builder(params).create(Optional.empty());
    }

    private static int villagerLevel(Mob mob) {
        return mob instanceof VillagerDataHolder holder ? holder.getVillagerData().getLevel() : 1;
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

    private static void pickupFeedback(ServerLevel level, Mob mob, int banked, int cost) {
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
