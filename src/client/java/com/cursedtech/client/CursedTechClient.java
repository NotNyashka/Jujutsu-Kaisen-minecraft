package com.cursedtech.client;

import com.cursedtech.client.anim.PlayerAnims;
import com.cursedtech.client.fx.FxManager;
import com.cursedtech.client.fx.ScreenShake;
import com.cursedtech.client.particle.ShadowParticle;
import com.cursedtech.client.particle.SparkParticle;
import com.cursedtech.client.render.DivineDogRenderer;
import com.cursedtech.client.render.JogoRenderer;
import com.cursedtech.client.render.NueRenderer;
import com.cursedtech.client.render.RikaRenderer;
import com.cursedtech.client.render.SpiritRenderer;
import com.cursedtech.client.render.TechniqueProjectileRenderer;
import com.cursedtech.client.screen.CharacterSelectScreen;
import com.cursedtech.client.screen.RadialMenuScreen;
import com.cursedtech.client.screen.TechniqueMenuScreen;
import com.cursedtech.net.DomainStatePayload;
import com.cursedtech.net.FxPayload;
import com.cursedtech.net.OpenSelectPayload;
import com.cursedtech.net.SyncPayload;
import com.cursedtech.registry.ModEntities;
import com.cursedtech.registry.ModParticles;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteProvider;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class CursedTechClient implements ClientModInitializer {
    public static KeyBinding RADIAL;
    public static KeyBinding MENU;

    @Override
    public void onInitializeClient() {
        RADIAL = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.cursedtech.radial", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.cursedtech"));
        MENU = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.cursedtech.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_J, "key.categories.cursedtech"));

        ClientPlayNetworking.registerGlobalReceiver(SyncPayload.ID, (payload, context) -> ClientState.apply(payload));
        ClientPlayNetworking.registerGlobalReceiver(FxPayload.ID, (payload, context) -> FxManager.handle(payload));
        ClientPlayNetworking.registerGlobalReceiver(DomainStatePayload.ID, (payload, context) -> ClientDomains.apply(payload));
        ClientPlayNetworking.registerGlobalReceiver(OpenSelectPayload.ID, (payload, context) -> {
            MinecraftClient client = context.client();
            if (client.currentScreen == null) client.setScreen(new CharacterSelectScreen(payload.forced()));
            else ClientState.pendingSelect = payload.forced() ? 2 : 1;
        });
        PlayerAnims.init();
        com.cursedtech.client.render.CursedClothingRenderer.init();
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ClientState.reset();
            FxManager.clear();
            ClientDomains.clear();
        });

        EntityRendererRegistry.register(ModEntities.TECHNIQUE, TechniqueProjectileRenderer::new);
        EntityRendererRegistry.register(ModEntities.CURSED_SPIRIT, SpiritRenderer::new);
        EntityRendererRegistry.register(ModEntities.JOGO, JogoRenderer::new);
        EntityRendererRegistry.register(ModEntities.DIVINE_DOG, DivineDogRenderer::new);
        EntityRendererRegistry.register(ModEntities.NUE, NueRenderer::new);
        EntityRendererRegistry.register(ModEntities.RIKA, RikaRenderer::new);
        ParticleFactoryRegistry.getInstance().register(ModParticles.SHADOW, (FabricSpriteProvider sprites) -> new ShadowParticle.Factory(sprites));
        ParticleFactoryRegistry.getInstance().register(ModParticles.SPARK, (FabricSpriteProvider sprites) -> new SparkParticle.Factory(sprites));

        HudRenderCallback.EVENT.register(CursedHud::render);
        WorldRenderEvents.START.register(FxManager::beginFrame);
        WorldRenderEvents.AFTER_ENTITIES.register(FxManager::render);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            FxManager.tick();
            ScreenShake.tick();
            if (client.player == null) return;
            if (ClientState.pendingSelect != 0 && client.currentScreen == null) {
                client.setScreen(new CharacterSelectScreen(ClientState.pendingSelect == 2));
                ClientState.pendingSelect = 0;
            }
            while (MENU.wasPressed()) {
                if (client.currentScreen != null) continue;
                if (ClientState.def() == null) client.setScreen(new CharacterSelectScreen(false));
                else client.setScreen(new TechniqueMenuScreen());
            }
            while (RADIAL.wasPressed()) {
                // consumed; opening is driven by isPressed below
            }
            if (RADIAL.isPressed() && client.currentScreen == null) {
                if (ClientState.def() == null) client.setScreen(new CharacterSelectScreen(false));
                else client.setScreen(new RadialMenuScreen());
            }
        });
    }
}
