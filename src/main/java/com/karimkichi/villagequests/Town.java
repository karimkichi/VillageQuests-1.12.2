package com.karimkichi.villagequests;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.village.Village;
import net.minecraft.village.VillageDoorInfo;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingDestroyBlockEvent;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.event.world.ExplosionEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Бригада строителей, обстановка домов и запрет сна, пока рядом нечисть. */
public class Town {

    private static NBTTagList damage(NBTTagCompound chapel) {
        if (!chapel.hasKey("damage")) chapel.setTag("damage", new NBTTagList());
        return chapel.getTagList("damage", 10);
    }

    private static void remember(World world, NBTTagCompound chapel, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        // Сундуки и печи не запоминаем: их содержимое восстановить нельзя.
        if (block == Blocks.AIR || (block.hasTileEntity(state) && !(block instanceof BlockBed))) return;
        NBTTagCompound entry = new NBTTagCompound();
        entry.setLong("pos", pos.toLong());
        entry.setInteger("state", Block.getStateId(state));
        damage(chapel).appendTag(entry);
    }

    @SubscribeEvent
    public void explosion(ExplosionEvent.Detonate event) {
        World world = event.getWorld();
        if (world.isRemote || world.provider.getDimension() != 0
                || !(event.getExplosion().getExplosivePlacedBy() instanceof EntityCreeper)) return;
        Religion.Chapels chapels = Religion.Chapels.get(world);
        List<BlockPos> saved = new ArrayList<>();
        for (BlockPos pos : event.getAffectedBlocks()) {
            NBTTagCompound c = chapels.near(pos, 96);
            if (c == null || world.isAirBlock(pos)) continue;
            IBlockState state = world.getBlockState(pos);
            if (state.getBlock().hasTileEntity(state) && !(state.getBlock() instanceof BlockBed)) continue;
            remember(world, c, pos);
            saved.add(pos);
        }
        // Убираем сами и без выпадения предметов, чтобы ничего не дублировалось.
        event.getAffectedBlocks().removeAll(saved);
        for (BlockPos pos : saved) world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2);
        chapels.markDirty();
    }

    @SubscribeEvent
    public void zombieDoor(LivingDestroyBlockEvent event) {
        World world = event.getEntityLiving().world;
        if (world.isRemote || world.provider.getDimension() != 0
                || !(event.getEntityLiving() instanceof EntityZombie)
                || !(event.getState().getBlock() instanceof BlockDoor)) return;
        Religion.Chapels chapels = Religion.Chapels.get(world);
        NBTTagCompound c = chapels.near(event.getPos(), 96);
        if (c == null) return;
        BlockPos lower = world.getBlockState(event.getPos().down()).getBlock() instanceof BlockDoor
                ? event.getPos().down() : event.getPos();
        remember(world, c, lower);
        remember(world, c, lower.up());
        chapels.markDirty();
    }

    @SubscribeEvent
    public void tick(TickEvent.WorldTickEvent event) {
        World world = event.world;
        if (event.phase != TickEvent.Phase.END || world.isRemote || world.provider.getDimension() != 0
                || world.getTotalWorldTime() % 20 != 0) return;
        Religion.Chapels chapels = Religion.Chapels.get(world);
        for (int i = 0; i < chapels.list.tagCount(); i++) {
            NBTTagCompound c = chapels.list.getCompoundTagAt(i);
            BlockPos chapel = BlockPos.fromLong(c.getLong("pos"));
            if (!world.isAreaLoaded(chapel, 48)) continue;
            builders(world, c, chapel);
            if (world.getTotalWorldTime() % 200 == 0) furnish(world, c, chapel);
            chapels.markDirty();
        }
    }

    private void builders(World world, NBTTagCompound c, BlockPos chapel) {
        List<EntityBuilder> team = new ArrayList<>();
        for (Entity e : world.loadedEntityList) {
            if (e instanceof EntityBuilder && !e.isDead && e.getEntityData().getLong("vq_owner_b") == c.getLong("pos")) {
                team.add((EntityBuilder) e);
            }
        }
        for (int i = team.size(); i < 2; i++) {
            EntityBuilder b = new EntityBuilder(world);
            BlockPos at = world.getTopSolidOrLiquidBlock(chapel.add(i == 0 ? -2 : 2, 0, -7));
            b.setPosition(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            b.getEntityData().setLong("vq_owner_b", c.getLong("pos"));
            b.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.3);
            world.spawnEntity(b);
            team.add(b);
        }
        NBTTagList list = damage(c);
        // Во время набега не чинят, а прячутся у часовни.
        if (c.getBoolean("active") || list.tagCount() == 0) {
            for (EntityBuilder b : team) {
                if (b.getDistanceSqToCenter(chapel) > 100) {
                    b.getNavigator().tryMoveToXYZ(chapel.getX() + 0.5, chapel.getY(), chapel.getZ() - 4, 0.8);
                }
            }
            return;
        }
        for (EntityBuilder b : team) {
            if (list.tagCount() == 0) break;
            // Всегда берём самый нижний блок: стены растут снизу вверх.
            int low = 0;
            for (int i = 1; i < list.tagCount(); i++) {
                if (BlockPos.fromLong(list.getCompoundTagAt(i).getLong("pos")).getY()
                        < BlockPos.fromLong(list.getCompoundTagAt(low).getLong("pos")).getY()) low = i;
            }
            NBTTagCompound entry = list.getCompoundTagAt(low);
            BlockPos pos = BlockPos.fromLong(entry.getLong("pos"));
            int waited = b.getEntityData().getInteger("vq_wait");
            double dx = b.posX - pos.getX() - 0.5, dz = b.posZ - pos.getZ() - 0.5;
            if (dx * dx + dz * dz > 16 && waited < 10) {
                b.getNavigator().tryMoveToXYZ(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.9);
                b.getEntityData().setInteger("vq_wait", waited + 1);
                continue;
            }
            // Не замуровываем того, кто стоит на месте блока.
            if (!world.getEntitiesWithinAABB(net.minecraft.entity.EntityLivingBase.class,
                    new AxisAlignedBB(pos)).isEmpty()) continue;
            b.getEntityData().setInteger("vq_wait", 0);
            b.getLookHelper().setLookPosition(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 30, 30);
            b.cast();
            // Если игрок уже сам что-то поставил на это место, не трогаем.
            if (world.getBlockState(pos).getMaterial().isReplaceable()) {
                world.setBlockState(pos, Block.getStateById(entry.getInteger("state")), 2);
                world.playSound(null, pos, SoundEvents.BLOCK_WOOD_PLACE, SoundCategory.BLOCKS, 1.0F, 1.0F);
                ((WorldServer) world).spawnParticle(EnumParticleTypes.VILLAGER_HAPPY,
                        pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.4, 0.4, 0.4, 0.0);
            }
            list.removeTag(low);
        }
    }

    /** Ставит кровать и утварь в дома, где их ещё нет. */
    private void furnish(World world, NBTTagCompound c, BlockPos chapel) {
        Village village = world.getVillageCollection().getNearestVillage(chapel, 48);
        if (village == null) return;
        NBTTagCompound done = c.getCompoundTag("furnished");
        c.setTag("furnished", done);
        for (VillageDoorInfo door : village.getVillageDoorInfoList()) {
            String key = String.valueOf(door.getDoorBlockPos().toLong());
            if (done.getBoolean(key) || !world.isAreaLoaded(door.getDoorBlockPos(), 10)) continue;
            done.setBoolean(key, true);
            room(world, door.getDoorBlockPos(), door.getInsideBlockPos());
        }
    }

    private boolean floor(World world, BlockPos p) {
        if (!world.isAirBlock(p) || !world.isAirBlock(p.up())
                || !world.getBlockState(p.down()).isFullBlock()) return false;
        for (int y = 2; y <= 6; y++) {
            if (!world.isAirBlock(p.up(y))) return true;
        }
        return false;
    }

    private void room(World world, BlockPos door, BlockPos inside) {
        int sx = Integer.signum(inside.getX() - door.getX()), sz = Integer.signum(inside.getZ() - door.getZ());
        BlockPos start = door.add(sx, 0, sz);
        Set<BlockPos> cells = new LinkedHashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            if (cells.contains(p) || !floor(world, p)) continue;
            cells.add(p);
            // Слишком большое пространство - это не дом.
            if (cells.size() > 40) return;
            for (EnumFacing f : EnumFacing.HORIZONTALS) queue.add(p.offset(f));
        }
        if (cells.size() < 5) return;
        for (BlockPos p : cells) {
            if (world.getBlockState(p.down()).getBlock() == Blocks.BED) return;
        }
        BlockPos bed = null;
        for (BlockPos foot : cells) {
            if (foot.distanceSq(start) < 2) continue;
            for (EnumFacing f : EnumFacing.HORIZONTALS) {
                BlockPos head = foot.offset(f);
                // Изголовье у стены.
                if (!cells.contains(head) || head.distanceSq(start) < 2
                        || !world.getBlockState(head.offset(f)).isFullBlock()) continue;
                IBlockState state = Blocks.BED.getDefaultState().withProperty(BlockHorizontal.FACING, f);
                world.setBlockState(foot, state.withProperty(BlockBed.PART, BlockBed.EnumPartType.FOOT), 2);
                world.setBlockState(head, state.withProperty(BlockBed.PART, BlockBed.EnumPartType.HEAD), 2);
                bed = head;
                break;
            }
            if (bed != null) break;
        }
        Block[] things = {Blocks.CRAFTING_TABLE, Blocks.BOOKSHELF};
        int placed = 0;
        for (BlockPos p : cells) {
            if (placed >= things.length || cells.size() < 7) break;
            if (p.distanceSq(start) < 3 || !world.isAirBlock(p)) continue;
            int walls = 0;
            for (EnumFacing f : EnumFacing.HORIZONTALS) {
                if (world.getBlockState(p.offset(f)).isFullBlock()) walls++;
            }
            // Только в углах, чтобы не перегородить проход.
            if (walls >= 2) world.setBlockState(p, things[placed++].getDefaultState(), 2);
        }
    }

    @SubscribeEvent
    public void sleep(PlayerSleepInBedEvent event) {
        EntityPlayer player = event.getEntityPlayer();
        World world = player.world;
        if (world.isRemote || world.provider.getDimension() != 0
                || world.getDifficulty() == EnumDifficulty.PEACEFUL) return;
        NBTTagCompound c = Religion.Chapels.get(world).near(event.getPos(), 96);
        if (c == null) return;
        int monsters = 0;
        for (Entity e : world.getEntitiesWithinAABB(Entity.class,
                new AxisAlignedBB(BlockPos.fromLong(c.getLong("pos"))).grow(56, 16, 56))) {
            // Мобы в пещерах под деревней не считаются.
            if (e instanceof IMob && !e.isDead
                    && (world.canSeeSky(new BlockPos(e)) || e.getEntityData().hasKey("vq_raid"))) monsters++;
        }
        long time = world.getWorldTime() % 24000;
        boolean waiting = VillageQuests.data(player).getBoolean("sworn") && !c.getBoolean("done")
                && time >= 12000 && time < 22000;
        if (monsters == 0 && !c.getBoolean("active") && !waiting) return;
        event.setResult(EntityPlayer.SleepResult.OTHER_PROBLEM);
        player.sendStatusMessage(new net.minecraft.util.text.TextComponentString(monsters > 0
                ? "§cИстребите нежить на территории деревни! Осталось: " + monsters
                : "§cНельзя спать: деревню ждёт набег нежити."), true);
    }
}
