package com.karimkichi.villagequests;

import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.ModelVillager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

/** Модели и текстуры. Текстуры рисуются кодом, картинки в ресурсах не нужны. */
@Mod.EventBusSubscriber(modid = "villagequests", value = Side.CLIENT)
public class ClientSetup {
    private static final Map<String, ResourceLocation> TEXTURES = new HashMap<>();

    @SubscribeEvent
    public static void renderers(ModelRegistryEvent event) {
        RenderingRegistry.registerEntityRenderingHandler(EntityRighteous.class,
                m -> new RenderMage<EntityRighteous>(m, "righteous"));
        RenderingRegistry.registerEntityRenderingHandler(EntityDarkMage.class,
                m -> new RenderMage<EntityDarkMage>(m, "dark"));
        RenderingRegistry.registerEntityRenderingHandler(EntityBuilder.class,
                m -> new RenderMage<EntityBuilder>(m, "builder"));
    }

    @SuppressWarnings("unchecked")
    static void addOutfits() {
        Render<?> render = Minecraft.getMinecraft().getRenderManager().entityRenderMap.get(EntityVillager.class);
        if (render instanceof RenderLivingBase) ((RenderLivingBase<EntityVillager>) render).addLayer(new Outfit());
    }

    static class MageModel extends ModelVillager {
        MageModel() {
            super(0.0F);
            ModelRenderer hood = new ModelRenderer(this).setTextureSize(64, 64);
            hood.setTextureOffset(32, 0).addBox(-4.0F, -10.0F, -4.0F, 8, 10, 8, 0.75F);
            villagerHead.addChild(hood);
        }

        @Override public void setRotationAngles(float a, float b, float age, float yaw, float pitch,
                                                float scale, Entity entity) {
            super.setRotationAngles(a, b, age, yaw, pitch, scale, entity);
            boolean casting = entity instanceof Mage && ((Mage) entity).isCasting();
            villagerArms.rotateAngleX = casting ? -2.2F + MathHelper.sin(age * 0.5F) * 0.25F : -0.75F;
            villagerArms.rotateAngleZ = casting ? MathHelper.cos(age * 0.35F) * 0.12F : 0.0F;
        }
    }

    static class RenderMage<T extends Mage> extends RenderLiving<T> {
        private final String skin;

        RenderMage(RenderManager manager, String skin) {
            super(manager, new MageModel(), 0.5F);
            this.skin = skin;
        }

        @Override protected ResourceLocation getEntityTexture(T entity) {
            return texture(skin);
        }
    }

    static class Outfit implements LayerRenderer<EntityVillager> {
        private final ModelVillager model = new ModelVillager(0.15F, 0.0F, 64, 128);
        private final ModelRenderer brim;

        Outfit() {
            ModelRenderer cap = new ModelRenderer(model).setTextureSize(64, 128);
            cap.setTextureOffset(32, 0).addBox(-4.0F, -10.0F, -4.0F, 8, 10, 8, 0.4F);
            model.villagerHead.addChild(cap);
            brim = new ModelRenderer(model).setTextureSize(64, 128);
            brim.setTextureOffset(0, 64).addBox(-7.0F, -8.5F, -7.0F, 14, 1, 14, 0.0F);
            model.villagerHead.addChild(brim);
        }

        @Override public void doRenderLayer(EntityVillager v, float swing, float amount, float partial,
                                            float age, float yaw, float pitch, float scale) {
            if (v.isChild() || v.isInvisible() || !v.hasCustomName()) return;
            String name = v.getCustomNameTag();
            brim.showModel = name.equals("Фермер") || name.equals("Рыбак") || name.equals("Пастух");
            Minecraft.getMinecraft().getTextureManager().bindTexture(texture(name));
            model.render(v, swing, amount, age, yaw, pitch, scale);
        }

        @Override public boolean shouldCombineTextures() { return false; }
    }

    static ResourceLocation texture(String key) {
        return TEXTURES.computeIfAbsent(key, k -> Minecraft.getMinecraft().getTextureManager()
                .getDynamicTextureLocation("villagequests", new DynamicTexture(paint(k))));
    }

    private static void rect(BufferedImage img, int x, int y, int w, int h, int color) {
        for (int i = x; i < x + w; i++) {
            for (int j = y; j < y + h; j++) {
                // Лёгкая «ткань», чтобы заливка не была плоской.
                int shade = color != 0 && (i * 7 + j * 13) % 5 == 0 ? 0x0A0A0A : 0;
                img.setRGB(i, j, color == 0 ? 0 : 0xFF000000 | Math.max(0, color - shade));
            }
        }
    }

    private static BufferedImage paint(String key) {
        if (key.equals("builder")) {
            BufferedImage img = paint("righteous");
            rect(img, 16, 20, 28, 18, 0x8B6438);
            rect(img, 0, 38, 28, 24, 0x6B4A2B);
            rect(img, 44, 22, 16, 12, 0x8B6438);
            rect(img, 40, 38, 24, 8, 0x8B6438);
            rect(img, 0, 22, 16, 16, 0x4A3520);
            rect(img, 32, 8, 32, 10, 0);
            rect(img, 40, 0, 16, 8, 0xE8B923);
            rect(img, 32, 8, 32, 3, 0xE8B923);
            return img;
        }
        if (key.equals("righteous") || key.equals("dark")) {
            boolean dark = key.equals("dark");
            BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
            int cloth = dark ? 0x2A1638 : 0xECECE6, trim = dark ? 0x9B30FF : 0xD4AF37;
            int skin = dark ? 0x8A8F9A : 0xBD8B72;
            rect(img, 8, 0, 16, 8, skin);
            rect(img, 0, 8, 32, 10, skin);
            rect(img, 24, 0, 8, 6, 0x966955);
            rect(img, 9, 12, 2, 1, dark ? 0xFF2040 : 0xFFFFFF);
            rect(img, 13, 12, 2, 1, dark ? 0xFF2040 : 0xFFFFFF);
            rect(img, 40, 0, 16, 8, cloth);
            rect(img, 32, 8, 32, 10, cloth);
            rect(img, 41, 9, 6, 9, 0);
            rect(img, 40, 8, 8, 1, trim);
            int[][] boxes = {{16, 20, 28, 18}, {0, 38, 28, 24}, {44, 22, 16, 12}, {40, 38, 24, 8}, {0, 22, 16, 16}};
            for (int[] b : boxes) rect(img, b[0], b[1], b[2], b[3], cloth);
            rect(img, 0, 60, 28, 2, trim);
            rect(img, 9, 44, 1, 16, trim);
            rect(img, 12, 44, 1, 16, trim);
            rect(img, 40, 45, 24, 1, trim);
            return img;
        }
        BufferedImage img = new BufferedImage(64, 128, BufferedImage.TYPE_INT_ARGB);
        int apron = 0, hat = 0, accent = 0x6B4A2B;
        switch (key) {
            case "Фермер": apron = 0x4F7A32; hat = 0xD9B85C; break;
            case "Рыбак": apron = 0x2F6690; hat = 0x6E8FA3; break;
            case "Пастух": apron = 0xD8CBB0; hat = 0x8B6438; break;
            case "Лучник": apron = 0x3E5C32; hat = 0x2F4A28; break;
            case "Кузнец": apron = 0x2B2B2B; accent = 0x9AA0A6; break;
            case "Мясник": apron = 0xE8E4DA; hat = 0xE8E4DA; accent = 0xA32D2D; break;
            case "Кожевник": apron = 0x8A5A2E; break;
            case "Библиотекарь": hat = 0x7A1F2B; accent = 0xD4AF37; break;
            case "Картограф": hat = 0x1F3A5F; accent = 0xD4AF37; break;
            case "Священник": accent = 0xD4AF37; break;
            default: accent = 0xC98A2E; break;
        }
        if (hat != 0) {
            rect(img, 40, 0, 16, 8, hat);
            rect(img, 32, 8, 32, 4, hat);
            rect(img, 32, 11, 32, 1, accent);
            rect(img, 0, 64, 56, 15, hat);
        }
        if (apron != 0) {
            rect(img, 6, 46, 8, 14, apron);
            rect(img, 6, 46, 8, 1, accent);
            rect(img, 8, 52, 4, 3, accent);
        }
        // Пояс и ворот есть у всех.
        rect(img, 0, 50, 6, 2, accent);
        rect(img, 14, 50, 14, 2, accent);
        rect(img, 22, 26, 8, 2, accent);
        if (key.equals("Священник")) rect(img, 9, 44, 2, 18, accent);
        return img;
    }
}
