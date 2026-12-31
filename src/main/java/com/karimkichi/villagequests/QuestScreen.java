package com.karimkichi.villagequests;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

public class QuestScreen extends GuiScreen {
    private static final int W = 320, H = 210;
    private NBTTagCompound data;
    private final List<Integer> quests = new ArrayList<>();
    private int selected;

    private QuestScreen(NBTTagCompound data) {
        this.data = data;
        for (int i = 0; i < Quest.ALL.size(); i++) {
            if (Quest.ALL.get(i).profession.equals(data.getString("profession"))) quests.add(i);
        }
    }

    static void show(NBTTagCompound tag) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> {
            if (tag.hasKey("righteous")) {
                mc.displayGuiScreen(new RighteousScreen(tag));
                return;
            }
            QuestScreen next = new QuestScreen(tag);
            if (mc.currentScreen instanceof QuestScreen) next.selected = ((QuestScreen) mc.currentScreen).selected;
            mc.displayGuiScreen(next);
        });
    }

    private Quest current() {
        return Quest.ALL.get(quests.get(selected));
    }

    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2; }

    @Override
    public void initGui() {
        buttonList.clear();
        for (int i = 0; i < quests.size(); i++) {
            addButton(new GuiButton(i, left() + 8, top() + 40 + i * 22, 118, 20, Quest.ALL.get(quests.get(i)).title));
        }
        addButton(new GuiButton(100, left() + 138, top() + H - 28, 110, 20, ""));
        addButton(new GuiButton(101, left() + 252, top() + H - 28, 60, 20, "Торговля"));
        refresh();
    }

    private boolean ready(Quest q) {
        return data.getInteger((q.mob.isEmpty() ? "inv_" : "p_") + q.id) >= q.count;
    }

    private void refresh() {
        Quest q = current();
        GuiButton action = buttonList.get(quests.size());
        boolean locked = VillageQuests.level(data.getInteger("trust")) < q.tier || q.locked(data);
        boolean active = data.getBoolean("on_" + q.id);
        action.displayString = locked ? "Закрыто" : active ? "Сдать задание" : "Взять задание";
        action.enabled = !locked && (!active || ready(q));
        for (int i = 0; i < quests.size(); i++) buttonList.get(i).enabled = i != selected;
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == 100 || button.id == 101) {
            int index = button.id == 101 ? -1 : quests.get(selected);
            Net.CHANNEL.sendToServer(new Net.Action(data.getInteger("villager"), index));
        } else {
            selected = button.id;
            refresh();
        }
    }

    private void bar(int x, int y, int w, int value, int max, int color) {
        drawRect(x, y, x + w, y + 8, 0xFF1A120B);
        int filled = max <= 0 ? w - 2 : (int) ((long) Math.min(value, max) * (w - 2) / max);
        drawRect(x + 1, y + 1, x + 1 + filled, y + 7, color);
    }

    private void icon(ItemStack stack, int x, int y, String label) {
        drawRect(x - 3, y - 3, x + 19, y + 19, 0xFF6B4A2B);
        drawRect(x - 2, y - 2, x + 18, y + 18, 0xFF2B1D11);
        RenderHelper.enableGUIStandardItemLighting();
        itemRender.renderItemAndEffectIntoGUI(stack, x, y);
        itemRender.renderItemOverlayIntoGUI(fontRenderer, stack, x, y, label);
        RenderHelper.disableStandardItemLighting();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        int x = left(), y = top();
        // Деревянная рамка и пергамент.
        drawRect(x - 3, y - 3, x + W + 3, y + H + 3, 0xFF3A2614);
        drawRect(x, y, x + W, y + H, 0xFF8B6438);
        drawRect(x + 4, y + 34, x + 130, y + H - 4, 0xFF5C3F22);
        drawRect(x + 134, y + 34, x + W - 4, y + H - 4, 0xFFE8D5A8);

        int trust = data.getInteger("trust");
        int level = VillageQuests.level(trust);
        boolean max = level == VillageQuests.TRUST_NEED.length - 1;
        drawString(fontRenderer, "§lДоска заданий", x + 8, y + 7, 0xFFE9A8);
        drawString(fontRenderer, "Доверие: " + VillageQuests.TRUST_NAMES[level], x + 138, y + 7, 0xFFFFFF);
        bar(x + 138, y + 19, 170, trust, max ? 0 : VillageQuests.TRUST_NEED[level + 1], 0xFF4CAF50);

        Quest q = current();
        int tx = x + 142;
        fontRenderer.drawString("§l" + q.title, tx, y + 42, 0x3A2614);
        fontRenderer.drawString("Сложность: " + "★★★★".substring(0, q.tier + 1), tx, y + 54, 0x9C6B00);
        fontRenderer.drawSplitString(q.text, tx, y + 68, 166, 0x4A3520);

        fontRenderer.drawString(q.mob.isEmpty() ? "Принести:" : "Победить:", tx, y + 98, 0x3A2614);
        fontRenderer.drawString("Награда:", tx + 100, y + 98, 0x3A2614);
        icon(q.icon, tx + 3, y + 112, "");
        fontRenderer.drawString("x" + q.count, tx + 27, y + 116, 0x3A2614);
        icon(q.reward, tx + 103, y + 112, String.valueOf(q.reward.getCount()));

        int have = data.getInteger((q.mob.isEmpty() ? "inv_" : "p_") + q.id);
        bar(tx, y + 140, 166, have, q.count, 0xFFE09B2D);
        fontRenderer.drawString("Прогресс: " + Math.min(have, q.count) + "/" + q.count, tx, y + 152, 0x3A2614);
        String status = level < q.tier ? "Нужно доверие: " + VillageQuests.TRUST_NAMES[q.tier]
                : q.locked(data) ? "Сначала: " + q.previous.title
                : "Выполнено раз: " + data.getInteger("done_" + q.id);
        fontRenderer.drawString(status, tx, y + 164, 0x6B4A2B);

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
