package com.karimkichi.villagequests;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

/** Общая основа для Праведника и Тёмного мага: неуязвимы и умеют колдовать. */
public abstract class Mage extends EntityCreature {
    private static final DataParameter<Integer> CASTING =
            EntityDataManager.createKey(Mage.class, DataSerializers.VARINT);

    protected Mage(World world) {
        super(world);
        setSize(0.6F, 1.95F);
        setEntityInvulnerable(true);
        enablePersistence();
    }

    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(CASTING, 0);
    }

    @Override protected void initEntityAI() {
        tasks.addTask(1, new EntityAIWatchClosest(this, EntityPlayer.class, 12.0F));
    }

    @Override public void onLivingUpdate() {
        super.onLivingUpdate();
        int left = dataManager.get(CASTING);
        if (!world.isRemote && left > 0) dataManager.set(CASTING, left - 1);
    }

    void cast() { dataManager.set(CASTING, 60); }

    boolean isCasting() { return dataManager.get(CASTING) > 0; }

    /** Свет клятвы и тьма защищают магов: урон проходит только из пустоты. */
    @Override public boolean attackEntityFrom(DamageSource source, float amount) {
        return source == DamageSource.OUT_OF_WORLD && super.attackEntityFrom(source, amount);
    }

    @Override protected boolean canDespawn() { return false; }
}
