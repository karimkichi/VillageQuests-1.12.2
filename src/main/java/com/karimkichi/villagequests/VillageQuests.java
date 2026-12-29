package com.karimkichi.villagequests;

import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.items.ItemHandlerHelper;

@Mod(modid = "villagequests", name = "Village Quests", version = "1.0.0",
        acceptedMinecraftVersions = "[1.12.2]", acceptableRemoteVersions = "*")
public class VillageQuests {

    private static final String[] RANKS = {"Новичок", "Помощник", "Мастер", "Легенда"};
    private static final int[] NEED = {16, 64, 256, 1000};

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onInteract(PlayerInteractEvent.EntityInteract event) {
        EntityPlayer player = event.getEntityPlayer();
        if (!(event.getTarget() instanceof EntityVillager) || !player.isSneaking()
                || event.getHand() != EnumHand.MAIN_HAND) {
            return;
        }
        EntityVillager villager = (EntityVillager) event.getTarget();
        if (villager.isChild()) {
            return;
        }

        String profession = String.valueOf(villager.getProfessionForge().getRegistryName());
        String line;
        String title;
        Item wanted;
        ItemStack[] rewards;
        if (profession.equals("minecraft:farmer")) {
            line = "farm";
            title = "пшеница";
            wanted = Items.WHEAT;
            rewards = new ItemStack[]{new ItemStack(Items.BREAD, 8), new ItemStack(Items.EMERALD, 8),
                    new ItemStack(Items.GOLDEN_CARROT, 32), new ItemStack(Items.DIAMOND, 16)};
        } else if (profession.equals("minecraft:smith")) {
            line = "smith";
            title = "железные слитки";
            wanted = Items.IRON_INGOT;
            rewards = new ItemStack[]{new ItemStack(Items.EMERALD, 4), new ItemStack(Items.IRON_PICKAXE),
                    new ItemStack(Items.DIAMOND, 12), new ItemStack(Blocks.DIAMOND_BLOCK, 4)};
        } else {
            return;
        }

        // Квест вместо окна торговли, на обеих сторонах.
        event.setCanceled(true);
        event.setCancellationResult(EnumActionResult.SUCCESS);
        if (player.world.isRemote) {
            return;
        }

        NBTTagCompound root = player.getEntityData();
        NBTTagCompound persisted = root.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        root.setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);

        int done = persisted.getInteger("vq_" + line + "_done");
        int have = persisted.getInteger("vq_" + line + "_have");
        int tier = Math.min(done, RANKS.length - 1);
        int need = NEED[tier];
        ItemStack held = player.getHeldItemMainhand();

        if (held.getItem() != wanted) {
            say(player, "[" + RANKS[tier] + "] Задание: " + title + " " + have + "/" + need
                    + ". Возьми их в руку, присядь и нажми на меня.");
            return;
        }

        int take = Math.min(held.getCount(), need - have);
        held.shrink(take);
        have += take;
        if (have < need) {
            say(player, "Принято: " + have + "/" + need + ".");
        } else {
            done++;
            have = 0;
            ItemHandlerHelper.giveItemToPlayer(player, rewards[tier]);
            say(player, "Задание выполнено! Вот твоя награда.");
        }
        persisted.setInteger("vq_" + line + "_done", done);
        persisted.setInteger("vq_" + line + "_have", have);
    }

    private static void say(EntityPlayer player, String text) {
        player.sendMessage(new TextComponentString(text));
    }
}
