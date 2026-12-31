package com.karimkichi.villagequests;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.enchantment.EnchantmentData;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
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
            if (p.getDistanceSq(pos) < 96 * 96 && !p.isSpectator()
                    && VillageQuests.data(p).getBoolean("sworn")) defenders.add(p);
        }
        boolean peaceful = world.getDifficulty() == EnumDifficulty.PEACEFUL;
        if (defenders.isEmpty() || peaceful) {
            hideBar(key);
            return;
        }
        if (time >= 11500 && time < 13000 && c.getLong("warned") != day) {
            c.setLong("warned", day);
            for (EntityPlayer p : defenders) Religion.say(p, "§eПраведник: солнце садится. Тёмный маг собирает орду!");
        }
        if (time >= 13000 && time < 18000 && c.getLong("raided") != day) {
            start(world, c, pos, defenders, day);
        } else if (c.getBoolean("active")) {
            fight(world, c, pos, defenders, time);
        }
        chapels.markDirty();
    }

    private static void start(World world, NBTTagCompound c, BlockPos pos, List<EntityPlayer> defenders, long day) {
        int wins = c.getInteger("count"), wanted = 6 + 2 * Math.min(wins, 7), spawned = 0;
        double base = world.rand.nextDouble() * Math.PI * 2;
        BlockPos magePos = null;
        for (int attempt = 0; attempt < wanted * 6 && spawned < wanted; attempt++) {
            double angle = base + (world.rand.nextDouble() - 0.5) * 1.6;
            int radius = 26 + world.rand.nextInt(12);
            BlockPos column = pos.add((int) (Math.cos(angle) * radius), 0, (int) (Math.sin(angle) * radius));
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
            world.spawnEntity(mob);
            particles(world, mob, EnumParticleTypes.SPELL_WITCH, 20);
            spawned++;
        }
        if (spawned == 0) return;
        c.setLong("raided", day);
        c.setBoolean("active", true);
        c.setBoolean("golem", false);
        c.setInteger("total", spawned);
        EntityDarkMage mage = new EntityDarkMage(world);
        mage.setPosition(magePos.getX() + 0.5, magePos.getY(), magePos.getZ() + 0.5);
        mage.getEntityData().setLong("vq_owner", pos.toLong());
        world.spawnEntity(mage);
        mage.cast();
        for (EntityPlayer p : defenders) {
            Religion.say(p, "§5Тёмный маг: эта деревня станет моей, " + p.getName() + "!");
        }
        bless(world, pos, defenders, wins);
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

        if (world.getTotalWorldTime() % 400 == 0) bless(world, pos, defenders, c.getInteger("count"));
        for (EntityPlayer p : defenders) {
            if (!c.getBoolean("golem") && (p.getHealth() <= 8 || p.getFoodStats().getFoodLevel() <= 6)) {
                c.setBoolean("golem", true);
                EntityIronGolem golem = new EntityIronGolem(world);
                BlockPos at = world.getTopSolidOrLiquidBlock(new BlockPos(p).add(2, 0, 2));
                golem.setPosition(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
                golem.setPlayerCreated(true);
                golem.getEntityData().setLong("vq_owner", key);
                world.spawnEntity(golem);
                particles(world, golem, EnumParticleTypes.END_ROD, 60);
                Religion.say(p, "§6Праведник: ты слабеешь! Страж клятвы, явись!");
            }
        }

        boolean dawn = time >= 23000 || time < 11500;
        if (alive > 0 && !dawn) return;
        c.setBoolean("active", false);
        hideBar(key);
        for (Entity e : new ArrayList<>(world.loadedEntityList)) {
            if (e.getEntityData().getLong("vq_owner") != key) continue;
            particles(world, e, EnumParticleTypes.CLOUD, 40);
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
