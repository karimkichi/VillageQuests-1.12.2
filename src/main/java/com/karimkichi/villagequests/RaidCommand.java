package com.karimkichi.villagequests;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;

/** /vqraid: переводит время на закат и говорит, чего не хватает для набега. */
public class RaidCommand extends CommandBase {
    @Override public String getName() { return "vqraid"; }

    @Override public String getUsage(ICommandSender sender) { return "/vqraid"; }

    @Override public int getRequiredPermissionLevel() { return 2; }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        EntityPlayerMP p = getCommandSenderAsPlayer(sender);
        WorldServer world = p.getServerWorld();
        Religion.Chapels chapels = Religion.Chapels.get(world);
        NBTTagCompound c = chapels.near(new BlockPos(p), 128);
        if (p.dimension != 0 || c == null) {
            Religion.say(p, "§cРядом нет часовни. Подойди к деревне с Праведником.");
        } else if (!VillageQuests.data(p).getBoolean("sworn")) {
            Religion.say(p, "§cСначала дай клятву Праведнику.");
        } else if (world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            Religion.say(p, "§cВыключи мирную сложность.");
        } else if (c.getBoolean("active")) {
            Religion.say(p, "§eНабег уже идёт.");
        } else {
            c.setBoolean("done", false);
            chapels.markDirty();
            world.setWorldTime(world.getWorldTime() / 24000 * 24000 + 13000);
            Religion.say(p, "§eСолнце садится...");
        }
    }
}
