package com.cursedtech.state;

import com.cursedtech.Fx;
import com.cursedtech.Scheduler;
import com.cursedtech.Tech;
import com.cursedtech.ability.Ability;
import com.cursedtech.ability.CharacterDef;
import com.cursedtech.ability.Characters;
import com.cursedtech.ability.YutaTechniques;
import com.cursedtech.net.OpenSelectPayload;
import com.cursedtech.net.SyncPayload;
import com.cursedtech.config.ModConfig;
import com.cursedtech.domain.DomainManager;
import com.cursedtech.registry.ModAttachments;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class PlayerStates {
    private static final Map<UUID, PlayerState> STATES = new HashMap<>();

    private PlayerStates() {}

    public static PlayerState get(PlayerEntity p) {
        return STATES.computeIfAbsent(p.getUuid(), u -> new PlayerState());
    }

    public static CharacterDef character(PlayerEntity p) {
        String id = p.getAttached(ModAttachments.CHARACTER);
        return id == null ? null : Characters.get(id);
    }

    public static boolean is(PlayerEntity p, String characterId) {
        CharacterDef def = character(p);
        return def != null && def.id().equals(characterId);
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) tick(p);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> STATES.clear());

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity p = handler.getPlayer();
            CharacterDef def = character(p);
            PlayerState st = get(p);
            if (def != null && st.energy <= 0) st.energy = def.maxEnergy();
            Scheduler.later(40, () -> {
                if (p.isRemoved()) return;
                sync(p);
                if (character(p) == null) ServerPlayNetworking.send(p, new OpenSelectPayload(true));
            });
        });

        // Gojo passive: Infinity stops projectiles.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayerEntity p && is(p, "gojo")) {
                PlayerState st = get(p);
                if (st.lock <= 0 && source.isIn(DamageTypeTags.IS_PROJECTILE) && (st.energy >= 5 || p.isCreative())) {
                    if (!p.isCreative()) st.energy -= 5;
                    Vec3d c = p.getPos().add(0, 1, 0);
                    Tech.particle(p.getServerWorld(), ParticleTypes.END_ROD, c, 12, 0.6, 0.02);
                    Tech.sound(p.getWorld(), c, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 1.2f, 1.6f);
                    p.sendMessage(Text.translatable("msg.cursedtech.infinity").formatted(Formatting.AQUA), true);
                    return false;
                }
            }
            return true;
        });
    }

    private static void tick(ServerPlayerEntity p) {
        PlayerState st = get(p);
        CharacterDef def = character(p);
        if (st.switchCooldown > 0) st.switchCooldown--;
        if (def == null) {
            if (++st.syncTimer >= 20) {
                st.syncTimer = 0;
                sync(p);
            }
            return;
        }
        if (st.energy < def.maxEnergy()) st.energy = Math.min(def.maxEnergy(), st.energy + 0.22f * def.regen());
        if (st.energy > def.maxEnergy()) st.energy = def.maxEnergy();
        for (int i = 0; i < st.cooldowns.length; i++) if (st.cooldowns[i] > 0) st.cooldowns[i]--;
        if (st.lock > 0) st.lock--;
        if (def.passive() != null && p.isAlive()) def.passive().tick(p, st);
        if (++st.syncTimer >= 2) {
            st.syncTimer = 0;
            sync(p);
        }
    }

    public static void sync(ServerPlayerEntity p) {
        CharacterDef def = character(p);
        PlayerState st = get(p);
        if (def == null) {
            ServerPlayNetworking.send(p, new SyncPayload("", 0, 100, 0, new int[0]));
            return;
        }
        int n = def.abilities().size();
        int[] cds = new int[n];
        System.arraycopy(st.cooldowns, 0, cds, 0, n);
        ServerPlayNetworking.send(p, new SyncPayload(def.id(), st.energy, def.maxEnergy(), st.lock, cds));
    }

    public static void cast(ServerPlayerEntity p, int index) {
        CharacterDef def = character(p);
        if (def == null) {
            ServerPlayNetworking.send(p, new OpenSelectPayload(true));
            return;
        }
        if (index < 0 || index >= def.abilities().size() || !p.isAlive() || p.isSpectator()) return;
        PlayerState st = get(p);
        Ability a = def.abilities().get(index);
        if (st.lock > 0) {
            p.sendMessage(Text.translatable("msg.cursedtech.locked").formatted(Formatting.DARK_RED), true);
            return;
        }
        if (st.cooldowns[index] > 0) {
            p.sendMessage(Text.translatable("msg.cursedtech.cooldown",
                Text.translatable("ability.cursedtech." + a.id()), String.format("%.1f", st.cooldowns[index] / 20f))
                .formatted(Formatting.GRAY), true);
            return;
        }
        if (!p.isCreative() && st.energy < a.cost()) {
            p.sendMessage(Text.translatable("msg.cursedtech.no_energy").formatted(Formatting.RED), true);
            return;
        }
        boolean ok;
        try {
            ok = a.caster().cast(p, st);
        } catch (Exception e) {
            com.cursedtech.CursedTech.LOGGER.error("Technique {} failed", a.id(), e);
            ok = false;
        }
        if (ok) {
            com.cursedtech.net.PlayerAnim.play(p, a.id());
            if (!p.isCreative()) st.energy -= a.cost();
            st.cooldowns[index] = p.isCreative() ? Math.min(a.cooldown(), 20) : a.cooldown();
            sync(p);
        }
    }

    public static void select(ServerPlayerEntity p, String id) {
        CharacterDef def = Characters.get(id);
        if (def == null) return;
        CharacterDef prev = character(p);
        PlayerState st = get(p);
        if (prev != null && prev.id().equals(id)) {
            p.sendMessage(Text.translatable("msg.cursedtech.switch_same").formatted(Formatting.GRAY), true);
            return;
        }
        if (prev != null && !p.isCreative()) {
            if (DomainManager.isInvolved(p)) {
                p.sendMessage(Text.translatable("msg.cursedtech.switch_domain").formatted(Formatting.RED), true);
                return;
            }
            if (st.switchCooldown > 0) {
                p.sendMessage(Text.translatable("msg.cursedtech.switch_cooldown", (st.switchCooldown + 19) / 20)
                    .formatted(Formatting.RED), true);
                return;
            }
        }
        if (prev == Characters.YUTA) YutaTechniques.dismiss(p);
        p.setAttached(ModAttachments.CHARACTER, id);
        if (prev == null || p.isCreative()) {
            st.reset(def.maxEnergy());
        } else {
            // switching keeps burnout, empties energy and puts every technique on cooldown
            int lock = st.lock;
            st.reset(0);
            st.lock = lock;
            java.util.Arrays.fill(st.cooldowns, ModConfig.get().switchPenaltyTicks);
            st.switchCooldown = ModConfig.get().switchCooldownTicks;
            p.sendMessage(Text.translatable("msg.cursedtech.switch_penalty").formatted(Formatting.GRAY), false);
        }
        sync(p);
        Vec3d c = p.getPos();
        Fx.send(p.getServerWorld(), Fx.RING, c.add(0, 0.1, 0), def.color(), 4f, 20);
        Fx.send(p.getServerWorld(), Fx.PILLAR, c, Vec3d.ZERO, def.color(), 1.2f, 30, 0);
        Tech.dust(p.getServerWorld(), def.color(), 1.5f, c.add(0, 1, 0), 40, 0.8);
        Tech.sound(p.getWorld(), c, SoundEvents.BLOCK_BEACON_POWER_SELECT, 1f, 1.2f);
        Tech.sound(p.getWorld(), c, SoundEvents.ENTITY_ILLUSIONER_CAST_SPELL, 1f, 0.8f);
        p.sendMessage(Text.translatable("msg.cursedtech.selected",
            Text.translatable("character.cursedtech." + id).formatted(Formatting.BOLD)), false);
        p.sendMessage(Text.translatable("msg.cursedtech.hint").formatted(Formatting.GRAY), false);
    }
}
