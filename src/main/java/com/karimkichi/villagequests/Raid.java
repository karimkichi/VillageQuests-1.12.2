package com.karimkichi.villagequests;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.enchantment.EnchantmentData;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityWitch;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemEnchantedBook;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.BossInfo;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.items.ItemHandlerHelper;

/** Закатные набеги Тёмного мага. Вызывается раз в секунду для каждой часовни. */
public class Raid {
    private static final Map<Long, BossInfoServer> BARS = new HashMap<>();
    private static final String[] TAUNTS = {
            "Я ещё вернусь, %s!", "Наслаждайся победой, %s. Она недолгая.",
            "Ты лишь отсрочил неизбежное, %s!", "Запомни этот закат, %s. Следующий будет темнее.",
            "Праведник не спасёт тебя вечно, %s!"};

    static void tick(World world, Religion.Chapels chapels, NBTTagCompound c, long day, long time) {
        long key = c.getLong("pos");
        BlockPos pos = BlockPos.fromLong(key);
        if (!world.isBlockLoaded(pos)) return;
        sanctuary(world, c, pos);
        List<EntityPlayer> defenders = new ArrayList<>();
        for (EntityPlayer p : world.playerEntities) {
            if (p.getDistanceSq(pos) < 128 * 128 && !p.isSpectator()
                    && VillageQuests.data(p).getBoolean("sworn")) defenders.add(p);
        }
        if (!c.getBoolean("active")) sendHome(world, pos);
        boolean peaceful = world.getDifficulty() == EnumDifficulty.PEACEFUL;
        if (defenders.isEmpty() || peaceful) {
            hideBar(key);
            return;
        }
        if (time >= 11500 && time < 13000 && c.getLong("warned") != day) {
            c.setLong("warned", day);
            for (EntityPlayer p : defenders) Religion.say(p, "§eПраведник: солнце садится. Тёмный маг собирает орду!");
        }
        // Каждое светлое время суток снова разрешает набег (важно после /time set).
        if (time < 12500) c.setBoolean("done", false);
        if (time >= 13000 && time < 22000 && !c.getBoolean("done") && !c.getBoolean("active")) {
            start(world, c, pos, defenders, day);
        } else if (c.getBoolean("active")) {
            fight(world, c, pos, defenders, time);
        }
        chapels.markDirty();
    }

    private static void start(World world, NBTTagCompound c, BlockPos pos, List<EntityPlayer> defenders, long day) {
        int wins = c.getInteger("count"), wanted = 6 + 2 * Math.min(wins, 7), spawned = 0;
        double base = world.rand.nextDouble() * Math.PI * 2;
        EntityPlayer first = defenders.get(0);
        BlockPos magePos = null;
        for (int attempt = 0; attempt < wanted * 12 && spawned < wanted; attempt++) {
            // Сначала с одной стороны, а если там вода или обрыв, то с любой.
            double angle = base + (world.rand.nextDouble() - 0.5) * (attempt < wanted * 4 ? 1.2 : 6.3);
            int radius = 18 + world.rand.nextInt(9);
            BlockPos column = new BlockPos(first).add((int) (Math.cos(angle) * radius), 0, (int) (Math.sin(angle) * radius));
            if (!world.isBlockLoaded(column)) continue;
            BlockPos at = world.getTopSolidOrLiquidBlock(column);
            if (world.getBlockState(at.down()).getMaterial().isLiquid()) continue;
            if (magePos == null) magePos = at;
            int kind = world.rand.nextInt(wins >= 3 ? 10 : 9);
            EntityLiving mob = kind < 5 ? new EntityZombie(world) : kind < 7 ? new EntitySkeleton(world)
                    : kind < 9 ? new EntitySpider(world) : new EntityWitch(world);
            mob.setPosition(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            mob.onInitialSpawn(world.getDifficultyForLocation(at), null);
            mob.getEntityData().setLong("vq_raid", pos.toLong());
            mob.enablePersistence();
            // Подсветка, чтобы орду было видно в темноте и за домами.
            mob.addPotionEffect(new PotionEffect(MobEffects.GLOWING, 12000, 0));
            world.spawnEntity(mob);
            particles(world, mob, EnumParticleTypes.SPELL_WITCH, 20);
            spawned++;
        }
        if (spawned == 0) return;
        c.setBoolean("done", true);
        c.setBoolean("called", false);
        c.setInteger("golems", 0);
        c.setBoolean("active", true);
        c.setInteger("total", spawned);
        EntityDarkMage mage = new EntityDarkMage(world);
        mage.setPosition(magePos.getX() + 0.5, magePos.getY(), magePos.getZ() + 0.5);
        mage.getEntityData().setLong("vq_owner", pos.toLong());
        mage.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.3);
        world.spawnEntity(mage);
        particles(world, mage, EnumParticleTypes.SMOKE_LARGE, 60);
        world.playSound(null, first.posX, first.posY, first.posZ, SoundEvents.ENTITY_WITHER_SPAWN,
                SoundCategory.HOSTILE, 0.4F, 1.0F);
        mage.cast();
        for (EntityPlayer p : defenders) {
            Religion.say(p, "§5Тёмный маг: эта деревня станет моей, " + p.getName() + "!");
            Religion.say(p, "§eНабег начался! Праведник в святилище может помочь.");
        }
    }

    private static void fight(World world, NBTTagCompound c, BlockPos pos, List<EntityPlayer> defenders, long time) {
        long key = pos.toLong();
        int alive = 0;
        for (Entity e : world.loadedEntityList) {
            if (!e.isDead && e.getEntityData().getLong("vq_raid") == key) alive++;
        }
        int total = Math.max(1, c.getInteger("total"));
        BossInfoServer bar = BARS.computeIfAbsent(key, k -> new BossInfoServer(
                new TextComponentString(""), BossInfo.Color.PURPLE, BossInfo.Overlay.PROGRESS));
        bar.setName(new TextComponentString("§dОрда Тёмного мага: убито " + (total - alive) + " из " + total));
        bar.setPercent((float) alive / total);
        for (EntityPlayer p : defenders) bar.addPlayer((EntityPlayerMP) p);
        for (EntityPlayerMP p : new ArrayList<>(bar.getPlayers())) {
            if (!defenders.contains(p)) bar.removePlayer(p);
        }

        lead(world, key, defenders);
        if (c.getBoolean("called") && world.getTotalWorldTime() % 200 == 0) {
            bless(world, pos, defenders, c.getInteger("count"));
        }
        for (EntityPlayer p : defenders) {
            if (c.getInteger("golems") == 0 && p.getHealth() <= 6 && p.isEntityAlive()) {
                int number = 1 + world.rand.nextInt(2);
                c.setInteger("golems", number);
                for (int i = 0; i < number; i++) dropGolem(world, p, key, i);
                Religion.say(p, "§6Праведник: " + pick(world, GOLEM_LINES));
            }
        }

        boolean dawn = time >= 23000 || time < 12500;
        if (alive > 0 && !dawn) return;
        c.setBoolean("active", false);
        hideBar(key);
        for (Entity e : new ArrayList<>(world.loadedEntityList)) {
            if (e.getEntityData().getLong("vq_owner") != key) continue;
            particles(world, e, EnumParticleTypes.SMOKE_LARGE, 80);
            particles(world, e, EnumParticleTypes.CLOUD, 30);
            world.playSound(null, e.posX, e.posY, e.posZ, SoundEvents.BLOCK_FIRE_EXTINGUISH,
                    SoundCategory.NEUTRAL, 1.0F, 0.8F);
            e.setDead();
        }
        if (alive > 0) {
            for (Entity e : world.loadedEntityList) {
                if (e.getEntityData().getLong("vq_raid") == key) e.setDead();
            }
            for (EntityPlayer p : defenders) Religion.say(p, "§5Тёмный маг: рассвет спас тебя, " + p.getName() + ".");
            return;
        }
        int wins = c.getInteger("count") + 1;
        c.setInteger("count", wins);
        String taunt = TAUNTS[world.rand.nextInt(TAUNTS.length)];
        for (EntityPlayer p : defenders) {
            Religion.say(p, "§5Тёмный маг: " + String.format(taunt, p.getName()));
            NBTTagCompound d = VillageQuests.data(p);
            d.setInteger("trust", d.getInteger("trust") + 20);
            d.setInteger("raids", d.getInteger("raids") + 1);
            ItemHandlerHelper.giveItemToPlayer(p, reward(wins));
            ItemHandlerHelper.giveItemToPlayer(p, new ItemStack(Items.EMERALD, 8));
            Religion.say(p, "§aПраведник: деревня спасена! Прими дар святилища. (+20 доверия)");
            world.playSound(null, p.posX, p.posY, p.posZ, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
                    SoundCategory.PLAYERS, 1.0F, 1.0F);
        }
    }

    private static final String[] GOLEM_LINES = {
            "Небеса, пошлите стражей! Держись, дитя!", "Железо и свет, явитесь на защиту!",
            "Ты ранен, но не один. Стражи, ко мне!", "Да падут с небес хранители клятвы!"};
    private static final String[] HELP_LINES = {
            "Начнём, сын мой.", "Встань крепко. Свет с тобой.", "Я услышал тебя. Сражайся без страха!",
            "Твоя клятва не напрасна. Прими мою силу.", "Пусть тьма увидит, что мы вместе."};

    private static String pick(World world, String[] lines) {
        return lines[world.rand.nextInt(lines.length)];
    }

    /** Игрок нажал кнопку помощи: Праведник поднимается на крышу и колдует. */
    static void help(World world, NBTTagCompound c, EntityPlayerMP player) {
        BlockPos pos = BlockPos.fromLong(c.getLong("pos"));
        if (!c.getBoolean("active") || c.getBoolean("called")) return;
        c.setBoolean("called", true);
        for (EntityRighteous r : world.getEntitiesWithinAABB(EntityRighteous.class,
                new AxisAlignedBB(pos).grow(12))) {
            particles(world, r, EnumParticleTypes.PORTAL, 60);
            r.setPositionAndUpdate(pos.getX() + 0.5, pos.getY() + 5, pos.getZ() + 0.5);
            particles(world, r, EnumParticleTypes.END_ROD, 60);
        }
        Religion.say(player, "§6Праведник: " + pick(world, HELP_LINES));
        List<EntityPlayer> one = new ArrayList<>();
        one.add(player);
        bless(world, pos, one, c.getInteger("count"));
    }

    private static void sendHome(World world, BlockPos pos) {
        for (EntityRighteous r : world.getEntitiesWithinAABB(EntityRighteous.class,
                new AxisAlignedBB(pos).grow(12))) {
            if (r.posY > pos.getY() + 3) r.setPositionAndUpdate(pos.getX() + 0.5, pos.getY(), pos.getZ() + 2.5);
        }
    }

    /** Орда идёт на защитников, а маг держится позади неё. */
    private static void lead(World world, long key, List<EntityPlayer> defenders) {
        double x = 0, z = 0;
        int count = 0;
        EntityLiving mage = null;
        for (Entity e : world.loadedEntityList) {
            if (e instanceof EntityDarkMage && e.getEntityData().getLong("vq_owner") == key) {
                mage = (EntityDarkMage) e;
            }
            if (e.isDead || !(e instanceof EntityLiving) || e.getEntityData().getLong("vq_raid") != key) continue;
            EntityLiving mob = (EntityLiving) e;
            EntityPlayer target = defenders.get(0);
            for (EntityPlayer p : defenders) {
                if (mob.getDistanceSq(p) < mob.getDistanceSq(target)) target = p;
            }
            if (!target.isCreative()) mob.setAttackTarget(target);
            if (mob.getDistanceSq(target) > 9) mob.getNavigator().tryMoveToEntityLiving(target, 1.0);
            x += mob.posX;
            z += mob.posZ;
            count++;
        }
        if (mage == null || count == 0) return;
        double cx = x / count, cz = z / count;
        if (mage.getDistanceSq(cx, mage.posY, cz) > 100) mage.getNavigator().tryMoveToXYZ(cx, mage.posY, cz, 0.8);
        if (world.rand.nextInt(6) == 0) {
            ((Mage) mage).cast();
            particles(world, mage, EnumParticleTypes.SPELL_WITCH, 30);
        }
    }

    private static void dropGolem(World world, EntityPlayer p, long key, int i) {
        EntityIronGolem golem = new EntityIronGolem(world);
        BlockPos ground = world.getTopSolidOrLiquidBlock(new BlockPos(p).add(i == 0 ? 2 : -2, 0, 2));
        golem.setPosition(ground.getX() + 0.5, Math.max(ground.getY(), p.posY) + 18, ground.getZ() + 0.5);
        golem.setPlayerCreated(true);
        golem.getEntityData().setLong("vq_owner", key);
        // Полное сопротивление на время падения.
        golem.addPotionEffect(new PotionEffect(MobEffects.RESISTANCE, 200, 4));
        world.spawnEntity(golem);
        particles(world, golem, EnumParticleTypes.END_ROD, 80);
    }

    private static ItemStack reward(int wins) {
        switch ((wins - 1) % 6) {
            case 0: return book(new EnchantmentData(Enchantments.SHARPNESS, 3));
            case 1: {
                ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
                sword.addEnchantment(Enchantments.SHARPNESS, 3);
                sword.setStackDisplayName("§6Клинок клятвы");
                return sword;
            }
            case 2: return book(new EnchantmentData(Enchantments.PROTECTION, 4));
            case 3: {
                ItemStack bow = new ItemStack(Items.BOW);
                bow.addEnchantment(Enchantments.POWER, 4);
                bow.setStackDisplayName("§6Лук рассвета");
                return bow;
            }
            case 4: return book(new EnchantmentData(Enchantments.MENDING, 1));
            default: return new ItemStack(Items.DIAMOND, 12);
        }
    }

    private static ItemStack book(EnchantmentData data) {
        return ItemEnchantedBook.getEnchantedItemStack(data);
    }

    private static void bless(World world, BlockPos pos, List<EntityPlayer> defenders, int wins) {
        for (EntityRighteous r : world.getEntitiesWithinAABB(EntityRighteous.class,
                new AxisAlignedBB(pos).grow(12))) {
            r.cast();
            particles(world, r, EnumParticleTypes.ENCHANTMENT_TABLE, 80);
        }
        for (EntityPlayer p : defenders) {
            p.addPotionEffect(new PotionEffect(MobEffects.STRENGTH, 500, 0));
            p.addPotionEffect(new PotionEffect(MobEffects.REGENERATION, 200, 0));
            p.addPotionEffect(new PotionEffect(MobEffects.RESISTANCE, 500, 0));
            if (wins >= 2) p.addPotionEffect(new PotionEffect(MobEffects.SPEED, 500, 0));
            particles(world, p, EnumParticleTypes.VILLAGER_HAPPY, 25);
        }
    }

    /** Стол зачарования и полки в часовне (ставятся и в часовнях из версии 3.0). */
    private static void sanctuary(World world, NBTTagCompound c, BlockPos pos) {
        if (c.getBoolean("altar")) return;
        c.setBoolean("altar", true);
        world.setBlockState(pos, Blocks.ENCHANTING_TABLE.getDefaultState(), 3);
        for (int side = -2; side <= 2; side += 4) {
            for (int z = -2; z <= 2; z++) {
                for (int y = 0; y < 2; y++) world.setBlockState(pos.add(side, y, z), Blocks.BOOKSHELF.getDefaultState(), 3);
            }
        }
    }

    private static void hideBar(long key) {
        BossInfoServer bar = BARS.remove(key);
        if (bar == null) return;
        for (EntityPlayerMP p : new ArrayList<>(bar.getPlayers())) bar.removePlayer(p);
    }

    private static void particles(World world, Entity at, EnumParticleTypes type, int count) {
        ((WorldServer) world).spawnParticle(type, at.posX, at.posY + 1.2, at.posZ, count, 0.5, 0.8, 0.5, 0.05);
    }
}
