package com.karimkichi.villagequests;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumHand;
import net.minecraft.world.World;

public class EntityRighteous extends Mage {
    public EntityRighteous(World world) {
        super(world);
        setCustomNameTag("§fПраведник");
    }

    @Override
    public boolean processInteract(EntityPlayer player, EnumHand hand) {
        if (hand == EnumHand.MAIN_HAND && player instanceof EntityPlayerMP) {
            Religion.open((EntityPlayerMP) player, this);
        }
        return true;
    }
}
