package com.karimkichi.villagequests;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/** Все задания мода. Чтобы добавить своё, допишите строку в static-блок. */
public class Quest {
    public static final List<Quest> ALL = new ArrayList<>();

    public final String id, profession, title, text, mob;
    public final ItemStack icon, reward;
    public final int count, tier;

    private Quest(String id, String profession, int tier, String title, String text,
                  ItemStack icon, int count, String mob, ItemStack reward) {
        this.id = id;
        this.profession = "minecraft:" + profession;
        this.tier = tier;
        this.title = title;
        this.text = text;
        this.icon = icon;
        this.count = count;
        this.mob = mob;
        this.reward = reward;
    }

    private static void give(String id, String prof, int tier, String title, String text,
                             Item item, int count, Item reward, int amount) {
        ALL.add(new Quest(id, prof, tier, title, text, new ItemStack(item), count, "", new ItemStack(reward, amount)));
    }

    private static void hunt(String id, String prof, int tier, String title, String text,
                             Item icon, String mob, int count, Item reward, int amount) {
        ALL.add(new Quest(id, prof, tier, title, text, new ItemStack(icon), count, mob, new ItemStack(reward, amount)));
    }

    private static Item block(net.minecraft.block.Block b) {
        return Item.getItemFromBlock(b);
    }

    static {
        String f = "farmer", s = "smith", l = "librarian", p = "priest", b = "butcher";
        give("f1", f, 0, "Первый урожай", "Амбары пусты. Принеси свежей пшеницы.", Items.WHEAT, 16, Items.BREAD, 8);
        give("f2", f, 0, "Морковная грядка", "Детям нужны витамины.", Items.CARROT, 32, Items.EMERALD, 4);
        give("f3", f, 1, "Картофельный обоз", "Торговый караван ждёт картошку.", Items.POTATO, 64, Items.EMERALD, 10);
        give("f4", f, 2, "Праздник тыквы", "Деревня готовит осеннюю ярмарку.", block(Blocks.PUMPKIN), 48, Items.GOLDEN_CARROT, 32);
        give("f5", f, 3, "Великая жатва", "Запасы на всю зиму для всей деревни.", Items.WHEAT, 512, Items.DIAMOND, 24);
        hunt("f6", f, 1, "Незваные гости", "Пауки облюбовали поля.", Items.STRING, "spider", 10, Items.EMERALD, 8);

        give("s1", s, 0, "Топливо для горна", "Горн остывает!", Items.COAL, 32, Items.EMERALD, 4);
        give("s2", s, 0, "Первая плавка", "Переплавь руду и принеси слитки.", Items.IRON_INGOT, 16, Items.IRON_PICKAXE, 1);
        give("s3", s, 1, "Золотой заказ", "Богатый купец хочет украшения.", Items.GOLD_INGOT, 24, Items.DIAMOND, 4);
        give("s4", s, 2, "Доспехи стражи", "Страже нужен металл.", Items.IRON_INGOT, 128, Items.DIAMOND_CHESTPLATE, 1);
        give("s5", s, 3, "Шедевр мастера", "Только легенда справится.", Items.DIAMOND, 32, Items.NETHER_STAR, 1);
        hunt("s6", s, 1, "Кости на переплавку", "Скелеты мешают шахтёрам.", Items.BOW, "skeleton", 15, Items.IRON_INGOT, 24);

        give("l1", l, 0, "Чистый лист", "Летописи негде писать.", Items.PAPER, 24, Items.EMERALD, 5);
        give("l2", l, 0, "Перья для писарей", "Пера не осталось ни одного.", Items.FEATHER, 16, Items.BOOK, 6);
        give("l3", l, 1, "Библиотека растёт", "Новые полки для новых знаний.", block(Blocks.BOOKSHELF), 8, Items.EXPERIENCE_BOTTLE, 24);
        give("l4", l, 2, "Тайны края", "Изучим жемчуг Эндера.", Items.ENDER_PEARL, 12, Items.EXPERIENCE_BOTTLE, 64);
        give("l5", l, 3, "Чёрное зеркало", "Обсидиан для стола чар.", block(Blocks.OBSIDIAN), 32, Items.DIAMOND, 20);
        hunt("l6", l, 2, "Ведьмины рецепты", "Отбери записи у ведьм.", Items.GLASS_BOTTLE, "witch", 3, Items.GOLDEN_APPLE, 6);

        give("p1", p, 0, "Очищение", "Сожжём нечистую плоть.", Items.ROTTEN_FLESH, 24, Items.EMERALD, 4);
        give("p2", p, 1, "Светлый алтарь", "Алтарю нужен свет.", Items.GLOWSTONE_DUST, 32, Items.GOLDEN_APPLE, 3);
        give("p3", p, 2, "Красный ритуал", "Древний обряд защиты.", Items.REDSTONE, 128, Items.ENDER_PEARL, 16);
        hunt("p4", p, 0, "Ночной дозор", "Зомби бродят у самых домов.", Items.IRON_SWORD, "zombie", 10, Items.BREAD, 16);
        hunt("p5", p, 2, "Тихий ужас", "Криперы взрывают стены.", Items.GUNPOWDER, "creeper", 20, Items.DIAMOND, 10);
        hunt("p6", p, 3, "Изгнание странников", "Эндермены тревожат святилище.", Items.ENDER_EYE, "enderman", 30, Items.ELYTRA, 1);

        give("b1", b, 0, "Мясная лавка", "Прилавок опустел.", Items.BEEF, 16, Items.EMERALD, 5);
        give("b2", b, 0, "Свиной заказ", "Харчевня ждёт поставку.", Items.PORKCHOP, 16, Items.COOKED_BEEF, 16);
        give("b3", b, 1, "Кожа для сёдел", "Конюху нужны сёдла.", Items.LEATHER, 32, Items.SADDLE, 1);
        give("b4", b, 2, "Пир старосты", "Жареное мясо на весь двор.", Items.COOKED_BEEF, 64, Items.GOLDEN_APPLE, 8);
        give("b5", b, 3, "Королевский банкет", "О нём будут слагать песни.", Items.COOKED_PORKCHOP, 256, Items.DIAMOND, 24);
        hunt("b6", b, 1, "Охрана стада", "Спаси скот от зомби.", Items.LEAD, "zombie", 20, Items.NAME_TAG, 2);
    }
}
