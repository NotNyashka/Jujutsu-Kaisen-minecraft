package com.cursedtech.client.anim;

import com.cursedtech.CursedTech;
import com.cursedtech.net.AnimPayload;
import dev.kosmx.playerAnim.api.IPlayable;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonConfiguration;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.api.layered.IActualAnimation;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
import dev.kosmx.playerAnim.core.util.Ease;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;

/** Plays technique body animations (assets/cursedtech/player_animations) through PlayerAnimator. */
public final class PlayerAnims {
    public static final Identifier LAYER = CursedTech.id("techniques");

    private PlayerAnims() {}

    public static void init() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(LAYER, 1000, player -> new ModifierLayer<>());
        ClientPlayNetworking.registerGlobalReceiver(AnimPayload.ID, (payload, context) -> play(payload.entityId(), payload.anim()));
    }

    public static void play(int entityId, String name) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null) return;
        Entity entity = client.world.getEntityById(entityId);
        if (!(entity instanceof AbstractClientPlayerEntity player)) return;
        IAnimation data = PlayerAnimationAccess.getPlayerAssociatedData(player).get(LAYER);
        if (!(data instanceof ModifierLayer<?> raw)) return;
        @SuppressWarnings("unchecked")
        ModifierLayer<IAnimation> layer = (ModifierLayer<IAnimation>) raw;
        IPlayable playable = PlayerAnimationRegistry.getAnimation(CursedTech.id(name));
        if (playable == null) return;
        IActualAnimation<?> anim = playable.playAnimation()
            .setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL)
            .setFirstPersonConfiguration(new FirstPersonConfiguration(true, true, true, true));
        layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(3, Ease.OUTQUAD), anim, true);
    }
}
