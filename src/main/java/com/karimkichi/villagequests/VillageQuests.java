package com.karimkichi.villagequests;

import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.AbstractSkeleton;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityWitch;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.items.ItemHandlerHelper;

@Mod(modid = "villagequests", name = "Village Quests", version = "6.0.0",
        acceptedMinecraftVersions = "[1.12.2]")
public class VillageQuests {

    static final int[] TRUST_NEED = {0, 30, 100, 250};
    static final String[] TRUST_NAMES = {"Незнакомец", "Знакомый", "Друг деревни", "Почётный житель"};

    @Mod.EventHandler
    public void serverStart(net.minecraftforge.fml.common.event.FMLServerStartingEvent event) {
        event.registerServerCommand(new RaidCommand());
    }

    /** Сообщение при входе: по нему видно, что стоит нужная версия. */
    @SubscribeEvent
    public void login(net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent event) {
        Religion.say(event.player, "§aVillage Quests 6.0 загружен. Проверка набега: /vqraid");
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        Net.init();
        net.minecraftforge.fml.common.registry.EntityRegistry.registerModEntity(
                new net.minecraft.util.ResourceLocation("villagequests", "righteous"), EntityRighteous.class,
                "villagequests.righteous", 0, this, 64, 3, true);
        net.minecraftforge.fml.common.registry.EntityRegistry.registerModEntity(
                new net.minecraft.util.ResourceLocation("villagequests", "dark_mage"), EntityDarkMage.class,
                "villagequests.dark_mage", 1, this, 64, 3, true);
        MinecraftForge.EVENT_BUS.register(new Religion());
        MinecraftForge.EVENT_BUS.register(new Life());
        MinecraftForge.EVENT_BUS.register(new Town());
        net.minecraftforge.fml.common.registry.EntityRegistry.registerModEntity(
                new net.minecraft.util.ResourceLocation("villagequests", "builder"), EntityBuilder.class,
                "villagequests.builder", 2, this, 64, 3, true);
        if (event.getSide().isClient()) ClientSetup.addOutfits();
        MinecraftForge.EVENT_BUS.register(this);
    }

    static int level(int trust) {
        int level = 0;
        while (level + 1 < TRUST_NEED.length && trust >= TRUST_NEED[level + 1]) level++;
        return level;
    }

    static NBTTagCompound data(EntityPlayer player) {
        NBTTagCompound root = player.getEntityData();
        NBTTagCompound persisted = root.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        root.setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
        NBTTagCompound mine = persisted.getCompoundTag("villagequests");
        persisted.setTag("villagequests", mine);
        return mine;
    }

    @SubscribeEvent
    public void onInteract(PlayerInteractEvent.EntityInteract event) {
        EntityPlayer player = event.getEntityPlayer();
        if (!(event.getTarget() instanceof EntityVillager) || !player.isSneaking()
                || event.getHand() != EnumHand.MAIN_HAND) return;
        EntityVillager villager = (EntityVillager) event.getTarget();
        if (villager.isChild()) return;
        String profession = "minecraft:" + Life.kind(villager, player);
        if (Quest.ALL.stream().noneMatch(q -> q.profession.equals(profession))) return;
        event.setCanceled(true);
        event.setCancellationResult(EnumActionResult.SUCCESS);
        if (!(player instanceof EntityPlayerMP)) return;
        if (!data(player).getBoolean("sworn")) {
            Religion.say(player, "Житель: я не доверяю чужакам. Ступай в часовню к Праведнику и дай клятву верности.");
            net.minecraft.nbt.NBTTagCompound c = Religion.Chapels.get(player.world)
                    .near(new net.minecraft.util.math.BlockPos(player), 128);
            if (c != null) {
                net.minecraft.util.math.BlockPos at = net.minecraft.util.math.BlockPos.fromLong(c.getLong("pos"));
                Religion.say(player, "Часовня: X " + at.getX() + ", Z " + at.getZ());
            }
            return;
        }
        open((EntityPlayerMP) player, villager);
    }

    private static String profession(EntityVillager villager) {
        return "minecraft:" + Life.kind(villager, null);
    }

    private static void open(EntityPlayerMP player, EntityVillager villager) {
        NBTTagCompound tag = data(player).copy();
        tag.setInteger("villager", villager.getEntityId());
        tag.setString("profession", profession(villager));
        // Сколько нужных предметов уже лежит в инвентаре.
        for (Quest q : Quest.ALL) {
            if (q.mob.isEmpty()) tag.setInteger("inv_" + q.id, countItems(player, q.icon));
        }
        Net.CHANNEL.sendTo(new Net.Open(tag), player);
    }

    static void act(EntityPlayerMP player, int villagerId, int index) {
        Entity entity = player.world.getEntityByID(villagerId);
        if (index == -3) {
            if (entity instanceof EntityRighteous && player.getDistanceSq(entity) <= 64
                    && data(player).getBoolean("sworn")) {
                Religion.Chapels chapels = Religion.Chapels.get(player.world);
                NBTTagCompound c = chapels.near(new net.minecraft.util.math.BlockPos(entity), 24);
                if (c != null) {
                    Raid.help(player.world, c, player);
                    chapels.markDirty();
                }
            }
            return;
        }
        if (index == -2) {
            if (entity instanceof EntityRighteous && player.getDistanceSq(entity) <= 64) {
                data(player).setBoolean("sworn", true);
                Religion.say(player, "§6Клятва принята. Теперь жители дадут тебе поручения.");
                sound(player, SoundEvents.ENTITY_PLAYER_LEVELUP);
            }
            return;
        }
        if (!data(player).getBoolean("sworn")) return;
        if (!(entity instanceof EntityVillager) || entity.isDead || player.getDistanceSq(entity) > 64) return;
        EntityVillager villager = (EntityVillager) entity;
        if (index == -1) {
            villager.setCustomer(player);
            player.displayVillagerTradeGui(villager);
            return;
        }
        if (index < 0 || index >= Quest.ALL.size()) return;
        Quest q = Quest.ALL.get(index);
        NBTTagCompound d = data(player);
        int trust = d.getInteger("trust");
        if (!q.profession.equals(profession(villager)) || level(trust) < q.tier || q.locked(d)) return;

        if (!d.getBoolean("on_" + q.id)) {
            d.setBoolean("on_" + q.id, true);
            d.setInteger("p_" + q.id, 0);
            sound(player, SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP);
        } else {
            boolean ready = q.mob.isEmpty()
                    ? countItems(player, q.icon) >= q.count
                    : d.getInteger("p_" + q.id) >= q.count;
            if (!ready) return;
            if (q.mob.isEmpty()) takeItems(player, q.icon, q.count);
            ItemStack reward = q.reward.copy();
            // Друзьям деревни платят больше: +10% за уровень доверия.
            if (reward.getMaxStackSize() > 1) {
                reward.setCount(Math.min(reward.getMaxStackSize(), reward.getCount() * (10 + level(trust)) / 10));
            }
            ItemHandlerHelper.giveItemToPlayer(player, reward);
            d.setBoolean("on_" + q.id, false);
            d.setInteger("done_" + q.id, d.getInteger("done_" + q.id) + 1);
            d.setInteger("trust", trust + 10 * (q.tier + 1));
            sound(player, SoundEvents.ENTITY_PLAYER_LEVELUP);
            if (level(trust + 10 * (q.tier + 1)) > level(trust)) {
                player.sendMessage(new TextComponentString("§6Новый уровень доверия: "
                        + TRUST_NAMES[level(trust + 10 * (q.tier + 1))] + "!"));
            }
        }
        open(player, villager);
    }

    @SubscribeEvent
    public void onDeath(LivingDeathEvent event) {
        if (!(event.getSource().getTrueSource() instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.getSource().getTrueSource();
        Entity dead = event.getEntity();
        String mob = dead instanceof EntityZombie ? "zombie"
                : dead instanceof AbstractSkeleton ? "skeleton"
                : dead instanceof EntitySpider ? "spider"
                : dead instanceof EntityCreeper ? "creeper"
                : dead instanceof EntityEnderman ? "enderman"
                : dead instanceof EntityWitch ? "witch" : "";
        if (mob.isEmpty()) return;
        NBTTagCompound d = data(player);
        for (Quest q : Quest.ALL) {
            int have = d.getInteger("p_" + q.id);
            if (q.mob.equals(mob) && d.getBoolean("on_" + q.id) && have < q.count) {
                d.setInteger("p_" + q.id, have + 1);
                player.sendStatusMessage(new TextComponentString(q.title + ": " + (have + 1) + "/" + q.count), true);
            }
        }
    }

    private static int countItems(EntityPlayer player, ItemStack wanted) {
        int total = 0;
        for (ItemStack stack : player.inventory.mainInventory) {
            if (ItemStack.areItemsEqual(stack, wanted)) total += stack.getCount();
        }
        return total;
    }

    private static void takeItems(EntityPlayer player, ItemStack wanted, int amount) {
        for (ItemStack stack : player.inventory.mainInventory) {
            if (amount > 0 && ItemStack.areItemsEqual(stack, wanted)) {
                int take = Math.min(amount, stack.getCount());
                stack.shrink(take);
                amount -= take;
            }
        }
        player.inventoryContainer.detectAndSendChanges();
    }

    private static void sound(EntityPlayer player, net.minecraft.util.SoundEvent sound) {
        player.world.playSound(null, player.posX, player.posY, player.posZ, sound, SoundCategory.PLAYERS, 0.7F, 1.0F);
    }
}
