package com.bastionbanner.world;

import com.bastionbanner.config.BastionConfig;
import com.bastionbanner.data.BastionSavedData;
import com.bastionbanner.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import javax.annotation.Nullable;

public final class CampBuilder {
    private CampBuilder() {}

    @Nullable
    public static BastionSavedData.CampRecord tryBuildForwardCamp(ServerLevel level, BlockPos citadelPos, BastionSavedData data) {
        RandomSource rand = level.getRandom();
        int minDist = BastionConfig.CAMP_MIN_DISTANCE.get();
        int maxDist = Math.max(minDist + 10, BastionConfig.CAMP_MAX_DISTANCE.get());

        BlockPos center = findNaturalFlatSite(level, citadelPos, minDist, maxDist, data, rand);
        if (center == null) {
            return null;
        }

        int baseY = center.getY();

        // 1. Level terrain foundation & clear air inside 9x9 footprint
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                BlockPos floor = new BlockPos(center.getX() + dx, baseY - 1, center.getZ() + dz);
                // Fill support columns underneath if on a gentle slope
                for (int dy = 1; dy <= 4; dy++) {
                    BlockPos below = floor.below(dy);
                    if (!level.getBlockState(below).isSolidRender(level, below)) {
                        level.setBlock(below, Blocks.DIRT.defaultBlockState(), 3);
                    } else {
                        break;
                    }
                }
                Block floorBlock = (Math.abs(dx) <= 2 && Math.abs(dz) <= 2 && rand.nextInt(3) == 0)
                        ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK;
                if (dx == 0 && dz == 0) floorBlock = Blocks.COBBLESTONE;
                level.setBlock(floor, floorBlock.defaultBlockState(), 3);

                // Clear space above ground
                for (int dy = 0; dy <= 5; dy++) {
                    BlockPos airPos = new BlockPos(center.getX() + dx, baseY + dy, center.getZ() + dz);
                    if (!level.getBlockState(airPos).isAir()) {
                        level.setBlock(airPos, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
        }

        // 2. Corner palisades with torches
        int[][] corners = {{-4, -4}, {-4, 4}, {4, -4}, {4, 4}};
        for (int[] c : corners) {
            BlockPos p = new BlockPos(center.getX() + c[0], baseY, center.getZ() + c[1]);
            level.setBlock(p, Blocks.DARK_OAK_LOG.defaultBlockState(), 3);
            level.setBlock(p.above(), Blocks.DARK_OAK_FENCE.defaultBlockState(), 3);
            level.setBlock(p.above(2), Blocks.TORCH.defaultBlockState(), 3);
        }
        // Short palisade segments along edges
        int[][] fences = {
                {-3, -4}, {-2, -4}, {2, -4}, {3, -4},
                {-3, 4},  {-2, 4},  {2, 4},  {3, 4},
                {-4, -3}, {-4, 3},  {4, -3}, {4, 3}
        };
        for (int[] f : fences) {
            level.setBlock(new BlockPos(center.getX() + f[0], baseY, center.getZ() + f[1]), Blocks.DARK_OAK_FENCE.defaultBlockState(), 3);
        }

        // 3. Dark Oak & Gray/Red Wool Raider Tent on the north-west side (dx: -3..1, dz: -3..-1)
        for (int dx = -3; dx <= 1; dx++) {
            for (int dz = -3; dz <= -1; dz++) {
                // Tent roof (pitched)
                Block wool = ((dx + dz) % 2 == 0) ? Blocks.GRAY_WOOL : Blocks.BLACK_WOOL;
                if (dz == -2) {
                    level.setBlock(new BlockPos(center.getX() + dx, baseY + 3, center.getZ() + dz), Blocks.RED_WOOL.defaultBlockState(), 3);
                } else {
                    level.setBlock(new BlockPos(center.getX() + dx, baseY + 2, center.getZ() + dz), wool.defaultBlockState(), 3);
                }
            }
        }
        // Tent poles
        level.setBlock(new BlockPos(center.getX() - 3, baseY, center.getZ() - 3), Blocks.DARK_OAK_FENCE.defaultBlockState(), 3);
        level.setBlock(new BlockPos(center.getX() - 3, baseY + 1, center.getZ() - 3), Blocks.DARK_OAK_FENCE.defaultBlockState(), 3);
        level.setBlock(new BlockPos(center.getX() + 1, baseY, center.getZ() - 3), Blocks.DARK_OAK_FENCE.defaultBlockState(), 3);
        level.setBlock(new BlockPos(center.getX() + 1, baseY + 1, center.getZ() - 3), Blocks.DARK_OAK_FENCE.defaultBlockState(), 3);
        level.setBlock(new BlockPos(center.getX() - 3, baseY, center.getZ() - 1), Blocks.DARK_OAK_FENCE.defaultBlockState(), 3);
        level.setBlock(new BlockPos(center.getX() - 3, baseY + 1, center.getZ() - 1), Blocks.DARK_OAK_FENCE.defaultBlockState(), 3);
        level.setBlock(new BlockPos(center.getX() + 1, baseY, center.getZ() - 1), Blocks.DARK_OAK_FENCE.defaultBlockState(), 3);
        level.setBlock(new BlockPos(center.getX() + 1, baseY + 1, center.getZ() - 1), Blocks.DARK_OAK_FENCE.defaultBlockState(), 3);

        // Inside tent: Crafting table, Barrel, and Loot Chest
        level.setBlock(new BlockPos(center.getX() - 2, baseY, center.getZ() - 2), Blocks.CRAFTING_TABLE.defaultBlockState(), 3);
        level.setBlock(new BlockPos(center.getX(), baseY, center.getZ() - 2), Blocks.BARREL.defaultBlockState(), 3);
        BlockPos chestPos = new BlockPos(center.getX() - 1, baseY, center.getZ() - 2);
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 3);
        fillCampLootChest(level, chestPos, rand);

        // 4. Campfire + log seats on the south side
        level.setBlock(new BlockPos(center.getX(), baseY, center.getZ() + 2), Blocks.CAMPFIRE.defaultBlockState(), 3);
        level.setBlock(new BlockPos(center.getX() - 2, baseY, center.getZ() + 2), Blocks.DARK_OAK_LOG.defaultBlockState(), 3);
        level.setBlock(new BlockPos(center.getX() + 2, baseY, center.getZ() + 2), Blocks.DARK_OAK_LOG.defaultBlockState(), 3);

        // 5. Central Raider Camp Banner on a 2-block tall post (the objective to destroy!)
        level.setBlock(center, Blocks.DARK_OAK_FENCE.defaultBlockState(), 3);
        level.setBlock(center.above(), Blocks.DARK_OAK_FENCE.defaultBlockState(), 3);
        BlockPos bannerPos = center.above(2);
        level.setBlock(bannerPos, ModBlocks.CAMP_BANNER.get().defaultBlockState(), 3);

        // 6. Spawn Camp Garrison (4 Pillagers + 1 Vindicator)
        spawnCampGarrison(level, center, rand);

        BastionSavedData.CampRecord record = new BastionSavedData.CampRecord(center, bannerPos, 20);
        data.addCamp(record);

        Component dir = DirectionUtil.getDirectionComponent(citadelPos, center);
        int dist = (int) Math.round(Math.sqrt(citadelPos.distSqr(center)));
        for (Player p : level.players()) {
            if (p.blockPosition().distSqr(citadelPos) < 220.0D * 220.0D) {
                p.sendSystemMessage(Component.translatable("msg.bastionbanner.camp.built", dir, dist));
            }
        }

        return record;
    }

    private static void spawnCampGarrison(ServerLevel level, BlockPos center, RandomSource rand) {
        int[][] offsets = {{2, 0}, {-2, 1}, {1, 3}, {-1, 3}};
        for (int[] off : offsets) {
            Pillager p = EntityType.PILLAGER.create(level);
            if (p != null) {
                p.moveTo(center.getX() + off[0] + 0.5D, center.getY(), center.getZ() + off[1] + 0.5D, rand.nextFloat() * 360.0F, 0.0F);
                p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
                p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                p.setPatrolLeader(false);
                p.setCanJoinRaid(false);
                p.setPersistenceRequired();
                p.goalSelector.addGoal(5, new SiegeRaiderGoals.TetherToAreaGoal(p, center, 16.0D));
                level.addFreshEntity(p);
            }
        }
        Vindicator captain = EntityType.VINDICATOR.create(level);
        if (captain != null) {
            captain.moveTo(center.getX() + 2.5D, center.getY(), center.getZ() - 1.5D, rand.nextFloat() * 360.0F, 0.0F);
            captain.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
            captain.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            captain.setPatrolLeader(false);
            captain.setCanJoinRaid(false);
            captain.setPersistenceRequired();
            captain.goalSelector.addGoal(5, new SiegeRaiderGoals.TetherToAreaGoal(captain, center, 14.0D));
            level.addFreshEntity(captain);
        }
    }

    private static void fillCampLootChest(ServerLevel level, BlockPos chestPos, RandomSource rand) {
        BlockEntity be = level.getBlockEntity(chestPos);
        if (!(be instanceof Container c)) {
            return;
        }
        c.setItem(0, new ItemStack(Items.EMERALD, 6 + rand.nextInt(10)));
        c.setItem(1, new ItemStack(Items.IRON_INGOT, 4 + rand.nextInt(8)));
        c.setItem(2, new ItemStack(Items.ARROW, 16 + rand.nextInt(24)));
        c.setItem(3, new ItemStack(Items.COOKED_PORKCHOP, 5 + rand.nextInt(6)));
        c.setItem(4, new ItemStack(Items.CROSSBOW, 1));
        c.setItem(5, new ItemStack(Items.GOLD_INGOT, 2 + rand.nextInt(5)));
        if (rand.nextInt(100) < 45) {
            ItemStack sword = new ItemStack(Items.IRON_SWORD);
            sword.enchant(Enchantments.SHARPNESS, 2);
            c.setItem(6, sword);
        } else {
            c.setItem(6, new ItemStack(Items.DIAMOND, 1 + rand.nextInt(2)));
        }
        c.setChanged();
    }

    @Nullable
    private static BlockPos findNaturalFlatSite(
            ServerLevel level,
            BlockPos citadelPos,
            int minDist,
            int maxDist,
            BastionSavedData data,
            RandomSource rand
    ) {
        int citadelRad = BastionConfig.CITADEL_RADIUS.get();
        int effectiveMin = Math.max(minDist, citadelRad + 24);

        for (int attempt = 0; attempt < 36; attempt++) {
            double angle = rand.nextDouble() * Math.PI * 2.0D;
            double dist = effectiveMin + rand.nextDouble() * Math.max(12, maxDist - effectiveMin);
            int cx = citadelPos.getX() + (int) Math.round(Math.cos(angle) * dist);
            int cz = citadelPos.getZ() + (int) Math.round(Math.sin(angle) * dist);
            BlockPos probe = new BlockPos(cx, citadelPos.getY(), cz);
            if (!level.isLoaded(probe)) {
                continue;
            }

            // Don't overlap existing camps
            boolean tooCloseToCamp = false;
            for (BastionSavedData.CampRecord existing : data.getCamps()) {
                if (existing.center().distSqr(probe) < 50.0D * 50.0D) {
                    tooCloseToCamp = true;
                    break;
                }
            }
            if (tooCloseToCamp) continue;

            int minY = Integer.MAX_VALUE;
            int maxY = Integer.MIN_VALUE;
            boolean valid = true;

            for (int dx = -4; dx <= 4 && valid; dx += 2) {
                for (int dz = -4; dz <= 4 && valid; dz += 2) {
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + dx, cz + dz);
                    if (y <= level.getMinBuildHeight() + 8) {
                        valid = false;
                        break;
                    }
                    BlockState ground = level.getBlockState(new BlockPos(cx + dx, y - 1, cz + dz));
                    if (!isNaturalSurface(ground)) {
                        valid = false;
                        break;
                    }
                    if (y < minY) minY = y;
                    if (y > maxY) maxY = y;
                }
            }

            if (valid && (maxY - minY) <= 3) {
                int centerY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
                return new BlockPos(cx, centerY, cz);
            }
        }
        return null;
    }

    private static boolean isNaturalSurface(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK)
                || state.is(Blocks.DIRT)
                || state.is(Blocks.COARSE_DIRT)
                || state.is(Blocks.PODZOL)
                || state.is(Blocks.SAND)
                || state.is(Blocks.RED_SAND)
                || state.is(Blocks.SNOW_BLOCK)
                || state.is(Blocks.STONE)
                || state.is(Blocks.GRAVEL)
                || state.is(Blocks.MYCELIUM)
                || state.is(Blocks.MUD)
                || state.is(Blocks.TERRACOTTA);
    }
}
