package com.karimkichi.villagequests;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.village.Village;
import net.minecraft.village.VillageDoorInfo;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Распорядок дня: днём жители на рабочих местах, ночью дома за запертой дверью. */
public class Life {
    /** Запертая дверь -> блок внутри дома. */
    private static final Map<BlockPos, BlockPos> LOCKED = new HashMap<>();

    private static final java.util.Set<EntityVillager> CALMED =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    /** Убирает бесцельные прогулки: житель ходит только по распорядку. */
    private static void calm(EntityVillager v) {
        if (!CALMED.add(v)) return;
        java.util.List<net.minecraft.entity.ai.EntityAIBase> remove = new java.util.ArrayList<>();
        for (net.minecraft.entity.ai.EntityAITasks.EntityAITaskEntry entry : v.tasks.taskEntries) {
            net.minecraft.entity.ai.EntityAIBase ai = entry.action;
            if (ai instanceof net.minecraft.entity.ai.EntityAIWander
                    || ai instanceof net.minecraft.entity.ai.EntityAIVillagerInteract
                    || ai instanceof net.minecraft.entity.ai.EntityAIPlay
                    || ai instanceof net.minecraft.entity.ai.EntityAIMoveTowardsRestriction) remove.add(ai);
        }
        remove.forEach(v.tasks::removeTask);
    }

    static String title(String kind) {
        switch (kind) {
            case "farmer": return "Фермер";
            case "fisherman": return "Рыбак";
            case "shepherd": return "Пастух";
            case "fletcher": return "Лучник";
            case "librarian": return "Библиотекарь";
            case "cartographer": return "Картограф";
            case "priest": return "Священник";
            case "smith": return "Кузнец";
            case "butcher": return "Мясник";
            case "leather": return "Кожевник";
            default: return "Простак";
        }
    }

    static String kind(EntityVillager villager, EntityPlayer player) {
        NBTTagCompound data = villager.getEntityData();
        if (data.hasKey("vq_kind")) return data.getString("vq_kind");
        if (player != null) villager.getRecipes(player);
        int career = villager.writeToNBT(new NBTTagCompound()).getInteger("Career");
        String profession = String.valueOf(villager.getProfessionForge().getRegistryName())
                .replace("minecraft:", "");
        String kind = profession;
        if (profession.equals("farmer") && career == 2) kind = "fisherman";
        if (profession.equals("farmer") && career == 3) kind = "shepherd";
        if (profession.equals("farmer") && career == 4) kind = "fletcher";
        if (profession.equals("librarian") && career == 2) kind = "cartographer";
        if (profession.equals("butcher") && career == 2) kind = "leather";
        if (career > 0 || profession.equals("nitwit")) {
            data.setString("vq_kind", kind);
            // Имя видно клиенту: по нему выбирается одежда.
            if (!villager.hasCustomName()) villager.setCustomNameTag(title(kind));
        }
        return kind;
    }

    @SubscribeEvent
    public void tick(TickEvent.WorldTickEvent event) {
        World world = event.world;
        if (event.phase != TickEvent.Phase.END || world.isRemote || world.provider.getDimension() != 0
                || world.getTotalWorldTime() % 40 != 0) return;
        long time = world.getWorldTime() % 24000;
        boolean night = time >= 12500 && time < 23500;
        LOCKED.clear();
        for (Entity entity : world.loadedEntityList) {
            if (!(entity instanceof EntityVillager) || entity.isDead) continue;
            EntityVillager v = (EntityVillager) entity;
            String kind = kind(v, world.getClosestPlayerToEntity(v, 48));
            calm(v);
            if (v.isTrading()) continue;
            if (night) goHome(world, v);
            else if (!v.isChild()) goWork(world, v, kind);
        }
    }

    private void goHome(World world, EntityVillager v) {
        NBTTagCompound data = v.getEntityData();
        if (!data.hasKey("vq_door")) {
            Village village = world.getVillageCollection().getNearestVillage(new BlockPos(v), 32);
            if (village == null) return;
            VillageDoorInfo best = null;
            for (VillageDoorInfo door : village.getVillageDoorInfoList()) {
                if (best == null || v.getDistanceSq(door.getDoorBlockPos()) < v.getDistanceSq(best.getDoorBlockPos())) {
                    best = door;
                }
            }
            if (best == null) return;
            data.setLong("vq_door", best.getDoorBlockPos().toLong());
            data.setLong("vq_home", best.getInsideBlockPos().toLong());
        }
        BlockPos door = BlockPos.fromLong(data.getLong("vq_door"));
        BlockPos home = BlockPos.fromLong(data.getLong("vq_home"));
        Block block = world.getBlockState(door).getBlock();
        if (!(block instanceof BlockDoor)) {
            data.removeTag("vq_door");
            return;
        }
        if (v.getDistanceSqToCenter(home) > 4) {
            v.getNavigator().tryMoveToXYZ(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0.6);
        } else {
            v.getNavigator().clearPath();
            ((BlockDoor) block).toggleDoor(world, door, false);
            LOCKED.put(door, home);
        }
    }

    private void goWork(World world, EntityVillager v, String kind) {
        NBTTagCompound data = v.getEntityData();
        // Рабочее место ищется один раз; если его сломали, ищется заново.
        if (data.hasKey("vq_work") && data.getBoolean("vq_station")
                && !isWorkBlock(world.getBlockState(BlockPos.fromLong(data.getLong("vq_work"))).getBlock(), kind)) {
            data.removeTag("vq_work");
        }
        if (!data.hasKey("vq_work")) {
            BlockPos from = new BlockPos(v), best = null;
            for (BlockPos p : BlockPos.getAllInBox(from.add(-20, -3, -20), from.add(20, 3, 20))) {
                if (world.isBlockLoaded(p) && isWorkBlock(world.getBlockState(p).getBlock(), kind)
                        && (best == null || p.distanceSq(from) < best.distanceSq(from))) best = p;
            }
            data.setBoolean("vq_station", best != null);
            // Нет подходящего места: ждёт игрока там, где стоит.
            data.setLong("vq_work", (best != null ? best : from).toLong());
        }
        BlockPos work = BlockPos.fromLong(data.getLong("vq_work"));
        v.setHomePosAndDistance(work, 3);
        if (v.getDistanceSqToCenter(work) > 6) {
            v.getNavigator().tryMoveToXYZ(work.getX() + 0.5, work.getY() + 1, work.getZ() + 0.5, 0.55);
        } else {
            v.getNavigator().clearPath();
        }
    }

    private boolean isWorkBlock(Block b, String kind) {
        switch (kind) {
            case "smith": return b == Blocks.FURNACE || b == Blocks.ANVIL;
            case "priest": return b == Blocks.LADDER || b == Blocks.BREWING_STAND;
            case "librarian":
            case "cartographer": return b == Blocks.BOOKSHELF || b == Blocks.CRAFTING_TABLE;
            case "farmer": return b == Blocks.FARMLAND;
            case "fisherman": return b == Blocks.WATER;
            case "shepherd": return b == Blocks.OAK_FENCE;
            case "fletcher": return b == Blocks.CRAFTING_TABLE;
            case "butcher": return b == Blocks.DOUBLE_STONE_SLAB;
            case "leather": return b == Blocks.CAULDRON;
            default: return false;
        }
    }

    @SubscribeEvent
    public void onDoor(PlayerInteractEvent.RightClickBlock event) {
        World world = event.getWorld();
        if (world.isRemote || !(world.getBlockState(event.getPos()).getBlock() instanceof BlockDoor)) return;
        BlockPos door = event.getPos();
        if (!LOCKED.containsKey(door)) door = door.down();
        BlockPos home = LOCKED.get(door);
        if (home == null) return;
        BlockPos outside = door.add(door.getX() - home.getX(), 0, door.getZ() - home.getZ());
        EntityPlayer player = event.getEntityPlayer();
        // Изнутри выйти можно.
        if (player.getDistanceSqToCenter(home) < player.getDistanceSqToCenter(outside)) return;
        event.setCanceled(true);
        event.setCancellationResult(EnumActionResult.FAIL);
        world.notifyBlockUpdate(door, world.getBlockState(door), world.getBlockState(door), 3);
        world.notifyBlockUpdate(door.up(), world.getBlockState(door.up()), world.getBlockState(door.up()), 3);
        player.sendStatusMessage(new net.minecraft.util.text.TextComponentString(
                "§7Заперто изнутри. Жители спят до рассвета."), true);
    }
}
