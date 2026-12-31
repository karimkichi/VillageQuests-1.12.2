package com.karimkichi.villagequests;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.nbt.NBTTagCompound;

public class RighteousScreen extends GuiScreen {
    private final NBTTagCompound data;

    private static final String[] ALARM = {
            "Зло близко. Я чувствую его дыхание у самых ворот.",
            "Тёмный маг здесь! Колокола молчат, но земля дрожит.",
            "Ночь пришла не одна, сын мой. Орда уже в деревне.",
            "Жители заперли двери. Теперь всё зависит от нас."};
    private static final String[] PLEA = {
            "Без вас я не справлюсь", "Благословите меня, отец", "Мне нужна ваша сила", "Помогите защитить деревню"};
    private final String alarm = ALARM[new java.util.Random().nextInt(ALARM.length)];
    private final String plea = PLEA[new java.util.Random().nextInt(PLEA.length)];

    RighteousScreen(NBTTagCompound data) {
        this.data = data;
    }

    @Override
    public void initGui() {
        buttonList.clear();
        String label = data.getBoolean("sworn") ? "Да хранит тебя свет" : "Принести клятву верности";
        if (data.getBoolean("sworn") && data.getBoolean("raid")) {
            label = data.getBoolean("called") ? "Я буду держаться" : plea;
        }
        addButton(new GuiButton(0, width / 2 - 90, height / 2 + 60, 180, 20, label));
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (!data.getBoolean("sworn")) {
            Net.CHANNEL.sendToServer(new Net.Action(data.getInteger("righteous"), -2));
        }
        if (data.getBoolean("sworn") && data.getBoolean("raid") && !data.getBoolean("called")) {
            Net.CHANNEL.sendToServer(new Net.Action(data.getInteger("righteous"), -3));
        }
        mc.displayGuiScreen(null);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        int x = width / 2 - 140, y = height / 2 - 95;
        drawRect(x - 3, y - 3, x + 283, y + 188, 0xFFD4AF37);
        drawRect(x, y, x + 280, y + 185, 0xFFF4F1E6);
        drawRect(x, y, x + 280, y + 24, 0xFF3A2614);
        drawCenteredString(fontRenderer, "§lЧасовня Праведника", width / 2, y + 8, 0xFFE9A8);
        String text = data.getBoolean("sworn")
                ? "Ты дал клятву. С каждым заходом солнца на деревню идёт нечисть: зомби, скелеты, пауки, а позже и ведьмы. Их ведёт Тёмный маг. "
                + "Возвращайся к закату с оружием и защити жителей.\n\nОтражено набегов: " + data.getInteger("raids")
                : "Странник, эта деревня в беде. С каждым заходом солнца на неё нападают злые твари. "
                + "Жители не доверяют чужакам и не дадут тебе поручений, пока ты не поклянёшься защищать деревню.\n\n"
                + "Клянёшься ли ты в верности этим людям?";
        if (data.getBoolean("sworn") && data.getBoolean("raid")) text = alarm;
        fontRenderer.drawSplitString(text, x + 14, y + 36, 252, 0x3A2614);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
