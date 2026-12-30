package com.karimkichi.villagequests;

import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.ModelVillager;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod.EventBusSubscriber(modid = "villagequests", value = Side.CLIENT)
public class ClientSetup {
    @SubscribeEvent
    public static void renderers(ModelRegistryEvent event) {
        RenderingRegistry.registerEntityRenderingHandler(EntityRighteous.class, RenderRighteous::new);
    }

    static class RenderRighteous extends RenderLiving<EntityRighteous> {
        private static final ResourceLocation TEXTURE =
                new ResourceLocation("villagequests", "textures/entity/righteous.png");

        RenderRighteous(RenderManager manager) {
            super(manager, hooded(), 0.5F);
        }

        private static ModelVillager hooded() {
            ModelVillager model = new ModelVillager(0.0F);
            ModelRenderer hood = new ModelRenderer(model).setTextureSize(64, 64);
            hood.setTextureOffset(32, 0).addBox(-4.0F, -10.0F, -4.0F, 8, 10, 8, 0.75F);
            model.villagerHead.addChild(hood);
            return model;
        }

        @Override
        protected ResourceLocation getEntityTexture(EntityRighteous entity) {
            return TEXTURE;
        }
    }
}
