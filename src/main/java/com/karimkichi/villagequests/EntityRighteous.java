package com.karimkichi.villagequests;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumHand;
import net.minecraft.world.World;

public class EntityRighteous extends EntityCreature {
    public EntityRighteous(World world) {
        super(world);
        setSize(0.6F, 1.95F);
        setEntityInvulnerable(true);
        enablePersistence();
        setCustomNameTag("§fПраведник");
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
        tasks.addTask(2, new EntityAILookIdle(this));
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }

    @Override
    public boolean processInteract(EntityPlayer player, EnumHand hand) {
        if (hand == EnumHand.MAIN_HAND && player instanceof EntityPlayerMP) {
            Religion.open((EntityPlayerMP) player, this);
        }
        return true;
    }
}
