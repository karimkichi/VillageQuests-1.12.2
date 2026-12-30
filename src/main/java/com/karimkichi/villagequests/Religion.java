package com.karimkichi.villagequests;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityWitch;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.village.Village;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.items.ItemHandlerHelper;

/** Часовни, клятва, закатные набеги и подсыпка провалов в деревнях. */
public class Religion {

    public static class Chapels extends WorldSavedData {
        NBTTagList list = new NBTTagList();

        public Chapels(String name) { super(name); }

        @Override public void readFromNBT(NBTTagCompound tag) { list = tag.getTagList("list", 10); }

        @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
            tag.setTag("list", list);
            return tag;
        }

        static Chapels get(World world) {
            Chapels data = (Chapels) world.getPerWorldStorage().getOrLoadData(Chapels.class, "villagequests");
            if (data == null) {
                data = new Chapels("villagequests");
                world.getPerWorldStorage().setData("villagequests", data);
            }
            return data;
        }

        NBTTagCompound near(BlockPos pos, int distance) {
            for (int i = 0; i < list.tagCount(); i++) {
                NBTTagCompound c = list.getCompoundTagAt(i);
                if (BlockPos.fromLong(c.getLong("pos")).distanceSq(pos) < (double) distance * distance) return c;
            }
            return null;
        }
    }

    static void open(EntityPlayerMP player, EntityRighteous righteous) {
        NBTTagCompound tag = VillageQuests.data(player).copy();
        tag.setInteger("righteous", righteous.getEntityId());
        Net.CHANNEL.sendTo(new Net.Open(tag), player);
    }

    static void say(EntityPlayer player, String text) {
        player.sendMessage(new TextComponentString(text));
    }

    @SubscribeEvent
    public void tick(TickEvent.WorldTickEvent event) {
        World world = event.world;
        if (event.phase != TickEvent.Phase.END || world.isRemote || world.provider.getDimension() != 0
                || world.getTotalWorldTime() % 20 != 0) return;
        Chapels chapels = Chapels.get(world);
        for (EntityPlayer player : world.playerEntities) {
            Village village = world.getVillageCollection().getNearestVillage(new BlockPos(player), 32);
            if (village != null && chapels.near(village.getCenter(), 128) == null) {
                build(world, chapels, village);
            }
        }
        long time = world.getWorldTime() % 24000, day = world.getWorldTime() / 24000 + 1;
        for (int i = 0; i < chapels.list.tagCount(); i++) {
            raid(world, chapels, chapels.list.getCompoundTagAt(i), day, time);
        }
    }

    private void raid(World world, Chapels chapels, NBTTagCompound c, long day, long time) {
        BlockPos pos = BlockPos.fromLong(c.getLong("pos"));
        List<EntityPlayer> defenders = new ArrayList<>();
        for (EntityPlayer p : world.playerEntities) {
            if (p.getDistanceSq(pos) < 96 * 96 && VillageQuests.data(p).getBoolean("sworn")) defenders.add(p);
        }
        if (defenders.isEmpty() || world.getDifficulty() == EnumDifficulty.PEACEFUL) return;

        if (time >= 11500 && time < 13000 && c.getLong("warned") != day) {
            c.setLong("warned", day);
            chapels.markDirty();
            for (EntityPlayer p : defenders) say(p, "§eПраведник: солнце садится. Готовься защищать деревню!");
        }
        if (time >= 13000 && time < 18000 && c.getLong("raided") != day) {
            int spawned = spawnWave(world, pos, c.getInteger("count"));
            if (spawned == 0) return;
            c.setLong("raided", day);
            c.setBoolean("active", true);
            chapels.markDirty();
            for (EntityPlayer p : defenders) say(p, "§cНабег на деревню! Врагов: " + spawned);
            return;
        }
        if (!c.getBoolean("active")) return;
        boolean alive = world.loadedEntityList.stream().anyMatch(
                e -> !e.isDead && e.getEntityData().getLong("vq_raid") == c.getLong("pos"));
        boolean dawn = time >= 23000 || time < 11500;
        if (alive && !dawn) return;
        c.setBoolean("active", false);
        chapels.markDirty();
        if (alive) {
            for (EntityPlayer p : defenders) say(p, "§7Настал рассвет, набег отбить не удалось.");
            return;
        }
        c.setInteger("count", c.getInteger("count") + 1);
        for (EntityPlayer p : defenders) {
            NBTTagCompound d = VillageQuests.data(p);
            d.setInteger("trust", d.getInteger("trust") + 20);
            d.setInteger("raids", d.getInteger("raids") + 1);
            ItemHandlerHelper.giveItemToPlayer(p, new ItemStack(Items.EMERALD, 8));
            say(p, "§aДеревня спасена! +20 доверия и 8 изумрудов.");
        }
    }

    private int spawnWave(World world, BlockPos center, int wins) {
        int wanted = 6 + 2 * Math.min(wins, 7), spawned = 0;
        for (int attempt = 0; attempt < wanted * 4 && spawned < wanted; attempt++) {
            double angle = world.rand.nextDouble() * Math.PI * 2;
            int radius = 28 + world.rand.nextInt(14);
            BlockPos column = center.add((int) (Math.cos(angle) * radius), 0, (int) (Math.sin(angle) * radius));
            if (!world.isBlockLoaded(column)) continue;
            BlockPos at = world.getTopSolidOrLiquidBlock(column);
            if (world.getBlockState(at.down()).getMaterial().isLiquid()) continue;
            int kind = world.rand.nextInt(wins >= 3 ? 10 : 9);
            EntityLiving mob = kind < 5 ? new EntityZombie(world) : kind < 7 ? new EntitySkeleton(world)
                    : kind < 9 ? new EntitySpider(world) : new EntityWitch(world);
            mob.setPosition(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            mob.onInitialSpawn(world.getDifficultyForLocation(at), null);
            mob.getEntityData().setLong("vq_raid", center.toLong());
            mob.enablePersistence();
            world.spawnEntity(mob);
            spawned++;
        }
        return spawned;
    }

    /** Ищет самое ровное свободное место рядом с деревней и ставит часовню 7x9. */
    private void build(World world, Chapels chapels, Village village) {
        BlockPos center = village.getCenter();
        if (!world.isAreaLoaded(center, 64)) return;
        BlockPos best = null;
        int bestSpread = 5;
        for (int radius = 12; radius <= 44; radius += 4) {
            for (int a = 0; a < 16; a++) {
                double angle = a * Math.PI / 8;
                BlockPos origin = center.add((int) (Math.cos(angle) * radius), 0, (int) (Math.sin(angle) * radius));
                int min = 255, max = 0;
                boolean natural = true;
                for (int x = 0; x < 7 && natural; x++) {
                    for (int z = 0; z < 9 && natural; z++) {
                        BlockPos top = world.getTopSolidOrLiquidBlock(origin.add(x, 0, z));
                        Material m = world.getBlockState(top.down()).getMaterial();
                        natural = m == Material.GRASS || m == Material.GROUND || m == Material.SAND;
                        Block under = world.getBlockState(top.down()).getBlock();
                        if (under == Blocks.FARMLAND || under == Blocks.GRASS_PATH) natural = false;
                        min = Math.min(min, top.getY());
                        max = Math.max(max, top.getY());
                    }
                }
                if (natural && max - min < bestSpread) {
                    bestSpread = max - min;
                    best = new BlockPos(origin.getX(), max, origin.getZ());
                }
            }
        }
        // Нет ровного места: ждём, пока игрок подгрузит больше местности.
        if (best == null) return;

        for (int x = 0; x < 7; x++) {
            for (int z = 0; z < 9; z++) {
                BlockPos floor = best.add(x, -1, z);
                for (BlockPos p = floor.down(); p.getY() > 1 && !world.getBlockState(p).getMaterial().isSolid(); p = p.down()) {
                    world.setBlockState(p, Blocks.COBBLESTONE.getDefaultState(), 2);
                }
                world.setBlockState(floor, Blocks.STONEBRICK.getDefaultState(), 2);
                boolean wall = x == 0 || x == 6 || z == 0 || z == 8;
                for (int y = 0; y < 5; y++) {
                    IBlockState state = Blocks.AIR.getDefaultState();
                    if (y == 4) state = Blocks.PLANKS.getDefaultState();
                    else if (wall) state = y == 2 && (x + z) % 3 == 0
                            ? Blocks.GLASS.getDefaultState() : Blocks.QUARTZ_BLOCK.getDefaultState();
                    if (z == 0 && x == 3 && y < 2) state = Blocks.AIR.getDefaultState();
                    world.setBlockState(floor.add(0, y + 1, 0), state, 2);
                }
            }
        }
        for (int y = 5; y < 8; y++) world.setBlockState(best.add(3, y - 1, 1), Blocks.QUARTZ_BLOCK.getDefaultState(), 2);
        world.setBlockState(best.add(2, 5, 1), Blocks.QUARTZ_BLOCK.getDefaultState(), 2);
        world.setBlockState(best.add(4, 5, 1), Blocks.QUARTZ_BLOCK.getDefaultState(), 2);
        world.setBlockState(best.add(1, 0, 7), Blocks.GLOWSTONE.getDefaultState(), 2);
        world.setBlockState(best.add(5, 0, 7), Blocks.GLOWSTONE.getDefaultState(), 2);
        world.setBlockState(best.add(3, 0, 7), Blocks.QUARTZ_BLOCK.getDefaultState(), 2);

        Entity righteous = new EntityRighteous(world);
        righteous.setPosition(best.getX() + 3.5, best.getY(), best.getZ() + 6.5);
        world.spawnEntity(righteous);
        NBTTagCompound c = new NBTTagCompound();
        c.setLong("pos", best.add(3, 0, 4).toLong());
        chapels.list.appendTag(c);
        chapels.markDirty();
        for (EntityPlayer p : world.playerEntities) {
            if (p.getDistanceSq(best) < 128 * 128) {
                say(p, "§fЧасовня Праведника: X " + (best.getX() + 3) + ", Y " + best.getY() + ", Z " + best.getZ());
            }
        }
    }

    /** Подсыпает неглубокие (до 2 блоков) пустоты под дорогами, грядками и полами. */
    @SubscribeEvent
    public void fillGaps(PopulateChunkEvent.Post event) {
        if (!event.isHasVillageGenerated()) return;
        World world = event.getWorld();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                BlockPos column = new BlockPos(event.getChunkX() * 16 + 8 + x, 0, event.getChunkZ() * 16 + 8 + z);
                BlockPos top = world.getHeight(column);
                for (int y = top.getY(); y > top.getY() - 12 && y > 60; y--) {
                    BlockPos p = new BlockPos(column.getX(), y, column.getZ());
                    Block b = world.getBlockState(p).getBlock();
                    if (b != Blocks.FARMLAND && b != Blocks.GRASS_PATH && b != Blocks.COBBLESTONE) continue;
                    int gap = 0;
                    while (gap < 3 && !world.getBlockState(p.down(gap + 1)).getMaterial().isSolid()) gap++;
                    if (gap < 3) {
                        for (int i = 1; i <= gap; i++) world.setBlockState(p.down(i), Blocks.DIRT.getDefaultState(), 2);
                    }
                }
            }
        }
    }
}
