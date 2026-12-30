package com.karimkichi.villagequests;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

public class Net {
    public static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel("villagequests");

    static void init() {
        CHANNEL.registerMessage(OpenHandler.class, Open.class, 0, Side.CLIENT);
        CHANNEL.registerMessage(ActionHandler.class, Action.class, 1, Side.SERVER);
    }

    public static class Open implements IMessage {
        NBTTagCompound tag;
        public Open() {}
        Open(NBTTagCompound tag) { this.tag = tag; }
        @Override public void fromBytes(ByteBuf buf) { tag = ByteBufUtils.readTag(buf); }
        @Override public void toBytes(ByteBuf buf) { ByteBufUtils.writeTag(buf, tag); }
    }

    /** quest = номер задания в Quest.ALL, -1 = открыть торговлю. */
    public static class Action implements IMessage {
        int villager, quest;
        public Action() {}
        Action(int villager, int quest) { this.villager = villager; this.quest = quest; }
        @Override public void fromBytes(ByteBuf buf) { villager = buf.readInt(); quest = buf.readInt(); }
        @Override public void toBytes(ByteBuf buf) { buf.writeInt(villager); buf.writeInt(quest); }
    }

    public static class OpenHandler implements IMessageHandler<Open, IMessage> {
        @Override public IMessage onMessage(Open msg, MessageContext ctx) {
            QuestScreen.show(msg.tag);
            return null;
        }
    }

    public static class ActionHandler implements IMessageHandler<Action, IMessage> {
        @Override public IMessage onMessage(Action msg, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> VillageQuests.act(player, msg.villager, msg.quest));
            return null;
        }
    }
}
