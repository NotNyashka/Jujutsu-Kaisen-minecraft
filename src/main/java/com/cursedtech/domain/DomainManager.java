package com.cursedtech.domain;

import com.cursedtech.CursedTech;
import com.cursedtech.Fx;
import com.cursedtech.Scheduler;
import com.cursedtech.Tech;
import com.cursedtech.ability.MegumiTechniques;
import com.cursedtech.ability.SukunaTechniques;
import com.cursedtech.config.ModConfig;
import com.cursedtech.entity.DivineDogEntity;
import com.cursedtech.item.InvertedSpearItem;
import com.cursedtech.net.DomainStatePayload;
import com.cursedtech.registry.ModParticles;
import com.cursedtech.registry.ModSounds;
import com.cursedtech.state.PlayerState;
import com.cursedtech.state.PlayerStates;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.Formatting;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Domain expansions: a closed barrier where the owner's technique always hits.
 * Everyone inside at the moment of expansion (owner included; creative, spectator and operators excluded)
 * is locked in until the domain ends; nobody can enter from outside.
 */
public final class DomainManager {
    public enum Type {
        VOID("void", 0x8FD8FF, 19, 200, Formatting.AQUA),
        SHRINE("shrine", 0xC0101E, 28, 240, Formatting.DARK_RED),
        GARDEN("garden", 0x3A2A7A, 18, 220, Formatting.DARK_PURPLE),
        SWORDS("swords", 0xE5AFE9, 20, 240, Formatting.LIGHT_PURPLE);

        public final String key;
        public final int color;
        public final double radius;
        public final int duration;
        public final Formatting format;

        Type(String key, int color, double radius, int duration, Formatting format) {
            this.key = key;
            this.color = color;
            this.radius = radius;
            this.duration = duration;
            this.format = format;
        }
    }

    public static final RegistryKey<DamageType> ESCAPE_DAMAGE =
        RegistryKey.of(RegistryKeys.DAMAGE_TYPE, CursedTech.id("domain_escape"));

    /** Non-player entities younger than this that show up inside were born inside (summons, spawns). */
    private static final int NEWBORN_AGE = 5;
    private static final double REACH = 4.5;
    private static final int SWING_INTERVAL = 10;
    private static final int SHRINE_PULSE_INTERVAL = 10;

    public static final class Domain {
        final UUID owner;
        final ServerPlayerEntity ownerRef;
        final ServerWorld world;
        final Vec3d center;
        final Type type;
        final int fxId;
        final boolean effects;
        final float maxHp;
        final Set<UUID> trapped = new HashSet<>();
        final float castYaw;
        List<DivineDogEntity> gardenDogs = List.of();
        float hp;
        int age;

        Domain(ServerPlayerEntity owner, Type type, boolean effects) {
            this.owner = owner.getUuid();
            this.ownerRef = owner;
            this.world = owner.getServerWorld();
            this.center = owner.getPos();
            this.castYaw = owner.getYaw();
            this.type = type;
            this.fxId = Fx.newId();
            this.effects = effects;
            this.maxHp = Math.max(1f, ModConfig.get().barrierHp);
            this.hp = maxHp;
        }

        public Vec3d center() { return center; }
        public double radius() { return type.radius; }
        public Type type() { return type; }
        public float hp() { return hp; }
        public float hpFraction() { return Math.max(0f, hp / maxHp); }
        public boolean isTrapped(Entity e) { return trapped.contains(e.getUuid()); }
        public boolean isActive() { return ACTIVE.contains(this); }
        public int remaining() { return Math.max(0, type.duration - age); }
    }

    private static final List<Domain> ACTIVE = new ArrayList<>();
    private static final Map<UUID, Integer> LAST_SWING = new HashMap<>();
    private static boolean stopping;

    private DomainManager() {}

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(DomainManager::tick);
        ServerLifecycleEvents.SERVER_STARTING.register(s -> {
            stopping = false;
            ACTIVE.clear();
            LAST_SWING.clear();
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> stopping = true);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
            ACTIVE.clear();
            LAST_SWING.clear();
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity p = handler.getPlayer();
            Scheduler.later(20, () -> {
                if (!p.isRemoved()) syncTo(p, true);
            });
        });
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> {
            for (Domain d : ACTIVE) if (d.world == origin) Fx.removeFor(player, d.fxId);
            syncTo(player, true);
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> release(entity));
        UseItemCallback.EVENT.register((player, world, hand) -> {
            ItemStack stack = player.getStackInHand(hand);
            if (!world.isClient && (stack.isOf(Items.ENDER_PEARL) || stack.isOf(Items.CHORUS_FRUIT)) && isTrapped(player)) {
                player.sendMessage(Text.translatable("msg.cursedtech.barrier_blocks").formatted(Formatting.DARK_RED), true);
                return TypedActionResult.fail(stack);
            }
            return TypedActionResult.pass(stack);
        });
    }

    // ---------------------------------------------------------------- queries

    public static boolean hasDomain(UUID owner) {
        for (Domain d : ACTIVE) if (d.owner.equals(owner)) return true;
        return false;
    }

    public static boolean owns(ServerPlayerEntity p, Type type) {
        if (p.isRemoved() || !p.isAlive()) return false;
        for (Domain d : ACTIVE) {
            if (d.owner.equals(p.getUuid()) && d.world == p.getServerWorld() && d.type == type) return true;
        }
        return false;
    }

    public static List<Domain> active() {
        return Collections.unmodifiableList(ACTIVE);
    }

    public static boolean isTrapped(Entity e) {
        for (Domain d : ACTIVE) if (d.world == e.getWorld() && d.trapped.contains(e.getUuid())) return true;
        return false;
    }

    /** Owns a domain or is locked inside one. */
    public static boolean isInvolved(PlayerEntity p) {
        return hasDomain(p.getUuid()) || isTrapped(p);
    }

    /** Creative, spectator and (if enabled in the config) operator players ignore barriers. */
    public static boolean exempt(Entity e) {
        if (e.isSpectator()) return true;
        if (!(e instanceof PlayerEntity p)) return false;
        if (p.isCreative()) return true;
        return ModConfig.get().opsIgnoreBarrier && !(p instanceof FakePlayer) && p.hasPermissionLevel(2);
    }

    /** Whether a technique may move the entity to the given point without crossing a barrier. */
    public static boolean canMoveTo(Entity e, Vec3d to) {
        if (exempt(e)) return true;
        for (Domain d : ACTIVE) {
            if (d.world != e.getWorld()) continue;
            double dist = to.distanceTo(d.center);
            if (d.trapped.contains(e.getUuid())) {
                if (dist > d.type.radius - 1.0) return false;
            } else if (dist < d.type.radius + 1.0) {
                return false;
            }
        }
        return true;
    }

    // ---------------------------------------------------------------- open / close

    public static boolean open(ServerPlayerEntity p, Type type) {
        return open(p, type, true) != null;
    }

    /** Opens a domain. effects = false only builds the barrier (used by tests). */
    public static Domain open(ServerPlayerEntity p, Type type, boolean effects) {
        if (hasDomain(p.getUuid())) {
            p.sendMessage(Text.translatable("msg.cursedtech.domain_active").formatted(Formatting.GRAY), true);
            return null;
        }
        ServerWorld w = p.getServerWorld();
        Domain d = new Domain(p, type, effects);
        double r = type.radius;
        for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, box(d.center, r),
            e -> e.isAlive() && !exempt(e) && e.squaredDistanceTo(d.center) <= r * r)) {
            d.trapped.add(e.getUuid());
        }
        if (!exempt(p)) d.trapped.add(p.getUuid());
        ACTIVE.add(d);

        Fx.sendAll(w, Fx.DOME, d.center, domeMetadata(d), type.color, (float) r, type.duration, d.fxId);
        Fx.send(w, Fx.RING, d.center.add(0, 0.1, 0), type.color, (float) r, 24);
        Fx.flashArea(w, d.center, r * 1.4, type == Type.VOID ? 0xFFFFFF : type.color, 0.18f);
        Fx.shake(w, d.center, 1.15f, 16, r * 1.8);
        Tech.sound(w, d.center, ModSounds.DOMAIN_OPEN, 3f, 1f);
        Tech.sound(w, d.center, SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, 2f, 0.6f);
        Tech.sound(w, d.center, SoundEvents.BLOCK_BEACON_ACTIVATE, 3f, 0.5f);
        Tech.sound(w, d.center, SoundEvents.BLOCK_END_PORTAL_SPAWN, 1f, 1.2f);

        Text title = Text.translatable("domain.cursedtech." + type.key).formatted(type.format, Formatting.BOLD);
        Text subtitle = Text.translatable("domain.cursedtech.expansion").formatted(Formatting.GRAY, Formatting.ITALIC);
        Text trappedMsg = Text.translatable("msg.cursedtech.trapped").formatted(Formatting.RED);
        for (ServerPlayerEntity sp : w.getPlayers()) {
            boolean inside = d.trapped.contains(sp.getUuid());
            if (inside || sp.squaredDistanceTo(d.center) < r * r * 4) {
                sp.networkHandler.sendPacket(new TitleFadeS2CPacket(5, 40, 15));
                sp.networkHandler.sendPacket(new SubtitleS2CPacket(subtitle));
                sp.networkHandler.sendPacket(new TitleS2CPacket(title));
            }
            if (inside && sp != p) sp.sendMessage(trappedMsg, false);
        }
        if (type == Type.GARDEN && effects) d.gardenDogs = MegumiTechniques.spawnDogs(p, 4, type.duration, true);
        broadcast(w);
        return d;
    }

    /** Closes the owner's domain (e.g. Inverted Spear hit). The owner burns out. */
    public static void closeFor(UUID owner) {
        for (Domain d : new ArrayList<>(ACTIVE)) if (d.owner.equals(owner)) close(d, true);
    }

    public static void close(Domain d, boolean burnout) {
        if (!ACTIVE.remove(d)) return;
        ServerWorld w = d.world;
        d.trapped.clear();
        for (DivineDogEntity dog : d.gardenDogs) {
            if (!dog.isRemoved()) dog.dismiss();
        }
        Fx.remove(w, d.fxId);
        Fx.send(w, Fx.RING, d.center.add(0, 0.2, 0), d.type.color, (float) d.type.radius, 18);
        Tech.sound(w, d.center, SoundEvents.BLOCK_GLASS_BREAK, 2f, 0.5f);
        Tech.sound(w, d.center, ModSounds.BARRIER_BREAK, 2.5f, 1f);
        Tech.particle(w, ParticleTypes.END_ROD, d.center.add(0, 2, 0), 24, d.type.radius * 0.5, 0.05);
        ServerPlayerEntity o = d.ownerRef;
        int ticks = ModConfig.get().burnoutTicks;
        if (burnout && ticks > 0 && !o.isRemoved() && o.isAlive()) {
            PlayerState st = PlayerStates.get(o);
            st.lock = Math.max(st.lock, ticks);
            if (!(o instanceof FakePlayer)) {
                o.sendMessage(Text.translatable("msg.cursedtech.burnout", ticks / 20).formatted(Formatting.DARK_GRAY), true);
                PlayerStates.sync(o);
            }
        }
        broadcast(w);
    }

    // ---------------------------------------------------------------- barrier damage

    /** Damages the barrier from outside. pierce (Inverted Spear) shatters it at once. Returns true if it broke. */
    public static boolean hitBarrier(Domain d, Vec3d at, float amount, Entity attacker, boolean pierce) {
        if (!ACTIVE.contains(d)) return false;
        ServerWorld w = d.world;
        if (!pierce) {
            d.hp -= Math.max(0.5f, amount);
            Fx.send(w, Fx.RING, at, d.type.color, 1.6f, 8);
            Vec3d rippleN = at.subtract(d.center);
            Fx.send(w, Fx.RIPPLE, d.center, rippleN.lengthSquared() > 1.0E-6 ? rippleN.normalize() : new Vec3d(0, 1, 0),
                d.type.color, (float) d.type.radius, 16, d.fxId);
            Tech.particle(w, ModParticles.SPARK, at, 10, 0.3, 0.25);
            Tech.sound(w, at, ModSounds.BARRIER_HIT, 1.6f, 0.85f + w.getRandom().nextFloat() * 0.3f);
            Tech.particle(w, ParticleTypes.ENCHANTED_HIT, at, 12, 0.3, 0.2);
            Tech.sound(w, at, SoundEvents.BLOCK_AMETHYST_BLOCK_HIT, 1.4f, 0.5f + w.getRandom().nextFloat() * 0.3f);
            if (attacker instanceof ServerPlayerEntity sp && !(sp instanceof FakePlayer)) {
                sp.sendMessage(Text.translatable("msg.cursedtech.barrier_hp", Math.max(0, Math.round(d.hpFraction() * 100)))
                    .formatted(d.type.format), true);
            }
            if (d.hp > 0) {
                broadcast(w);
                return false;
            }
        }
        Tech.sound(w, at, SoundEvents.BLOCK_GLASS_BREAK, 3f, 0.4f);
        Tech.sound(w, d.center, SoundEvents.ENTITY_GENERIC_EXPLODE, 1.5f, 0.6f);
        Tech.particle(w, ParticleTypes.END_ROD, at, 40, 1.0, 0.15);
        Fx.shake(w, d.center, 1.2f, 12, d.type.radius * 2);
        Text msg = Text.translatable("msg.cursedtech.barrier_broken").formatted(Formatting.GOLD, Formatting.BOLD);
        for (ServerPlayerEntity sp : w.getPlayers()) {
            if (sp.squaredDistanceTo(d.center) < d.type.radius * d.type.radius * 9) sp.sendMessage(msg, true);
        }
        close(d, true);
        return true;
    }

    /** Melee swing of a player standing outside: hits the barrier if it is within reach. */
    public static void onSwing(ServerPlayerEntity p) {
        if (ACTIVE.isEmpty() || p.isSpectator() || p.getServer() == null) return;
        int now = p.getServer().getTicks();
        Integer last = LAST_SWING.get(p.getUuid());
        if (last != null && now - last < SWING_INTERVAL) return;
        Vec3d eye = p.getEyePos();
        Vec3d look = p.getRotationVec(1.0f);
        for (Domain d : new ArrayList<>(ACTIVE)) {
            if (d.world != p.getServerWorld() || d.trapped.contains(p.getUuid())) continue;
            double r = d.type.radius;
            Vec3d oc = eye.subtract(d.center);
            double b = oc.dotProduct(look);
            double cc = oc.lengthSquared() - r * r;
            if (cc <= 0) continue;
            double disc = b * b - cc;
            if (disc < 0) continue;
            double t = -b - Math.sqrt(disc);
            if (t < 0 || t > REACH) continue;
            LAST_SWING.put(p.getUuid(), now);
            boolean spear = p.getMainHandStack().getItem() instanceof InvertedSpearItem;
            float dmg = (float) p.getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE);
            hitBarrier(d, eye.add(look.multiply(t)), dmg, p, spear);
            return;
        }
    }

    /** Stops technique projectiles at the barrier. Power zero checks the boundary without feedback or damage. */
    public static boolean blockProjectile(ServerWorld w, Vec3d from, Vec3d to, Entity shooter, float power) {
        if (ACTIVE.isEmpty() || (shooter != null && exempt(shooter))) return false;
        for (Domain d : new ArrayList<>(ACTIVE)) {
            if (d.world != w) continue;
            double r2 = d.type.radius * d.type.radius;
            boolean inFrom = from.squaredDistanceTo(d.center) < r2;
            boolean inTo = to.squaredDistanceTo(d.center) < r2;
            if (inFrom == inTo) continue;
            if (power <= 0f) return true;
            Vec3d at = intersect(from, to, d.center, d.type.radius);
            if (!inFrom) {
                hitBarrier(d, at, power * 1.5f, shooter, false);
            } else {
                Tech.particle(w, ParticleTypes.ENCHANTED_HIT, at, 10, 0.2, 0.1);
                Tech.sound(w, at, SoundEvents.BLOCK_AMETHYST_BLOCK_HIT, 1f, 1.4f);
            }
            return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- leaving the game

    /** Called when a player's connection closes. Logging out while locked in counts as death. */
    public static void onDisconnect(ServerPlayerEntity p, Text reason) {
        if (ACTIVE.isEmpty() || p == null) return;
        Domain d = null;
        for (Domain x : ACTIVE) {
            if (x.world == p.getServerWorld() && x.trapped.contains(p.getUuid())) {
                d = x;
                break;
            }
        }
        if (d == null) return;
        for (Domain x : ACTIVE) x.trapped.remove(p.getUuid());
        MinecraftServer server = p.getServer();
        if (stopping || server == null || !server.isRunning() || server.isStopping()) return;
        if (server.isHost(p.getGameProfile())) return;
        ModConfig cfg = ModConfig.get();
        boolean timeout = reason != null && reason.getContent() instanceof TranslatableTextContent t
            && "disconnect.timeout".equals(t.getKey());
        if (!cfg.logoutKills || (timeout && !cfg.timeoutKills) || !p.isAlive()) return;
        ServerWorld w = p.getServerWorld();
        Entity killer = d.ownerRef == p ? null : d.ownerRef;
        p.damage(escapeSource(w, killer), 1.0E6f);
        if (p.isAlive()) p.damage(escapeSource(w, null), 1.0E6f);
        if (p.isAlive()) p.kill();
        CursedTech.LOGGER.info("{} left the game while locked in a domain: counted as death", p.getName().getString());
    }

    public static DamageSource escapeSource(World w, Entity attacker) {
        return new DamageSource(w.getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(ESCAPE_DAMAGE), attacker);
    }

    public static void release(Entity e) {
        boolean changed = false;
        for (Domain d : ACTIVE) changed |= d.trapped.remove(e.getUuid());
        if (changed && e.getWorld() instanceof ServerWorld sw) broadcast(sw);
    }

    // ---------------------------------------------------------------- ticking

    private static void tick(MinecraftServer server) {
        for (Domain d : new ArrayList<>(ACTIVE)) {
            d.age++;
            ServerPlayerEntity owner = d.ownerRef;
            boolean ownerDown = owner.isRemoved() || !owner.isAlive();
            if (ownerDown || owner.getServerWorld() != d.world) {
                close(d, !ownerDown);
                continue;
            }
            if (d.age >= d.type.duration) {
                close(d, true);
                continue;
            }
            boolean changed = enforce(d);
            if (d.effects) tickDomain(d, owner);
            if (changed || d.age % 20 == 0) broadcast(d.world);
        }
    }

    /** Keeps trapped entities inside and everyone else outside. Returns true if the trapped set changed. */
    private static boolean enforce(Domain d) {
        ServerWorld w = d.world;
        Vec3d c = d.center;
        double r = d.type.radius;
        boolean changed = false;

        Iterator<UUID> it = d.trapped.iterator();
        while (it.hasNext()) {
            Entity ent = w.getEntity(it.next());
            if (!(ent instanceof LivingEntity e) || !e.isAlive() || exempt(e)) {
                it.remove();
                changed = true;
                continue;
            }
            Vec3d off = e.getPos().subtract(c);
            double dist = off.length();
            double half = e.getWidth() * 0.5;
            if (dist <= r - 0.35 - half) continue;
            Vec3d n = dist < 1.0E-4 ? new Vec3d(1, 0, 0) : off.multiply(1.0 / dist);
            Vec3d target = safeSpot(w, e, c.add(n.multiply(Math.max(0.5, r - 1.2 - half))), n.negate());
            place(e, target);
            Vec3d v = e.getVelocity();
            double out = v.dotProduct(n);
            if (out > 0) {
                e.setVelocity(v.subtract(n.multiply(out)));
                e.velocityModified = true;
            }
            if (e instanceof ServerPlayerEntity sp && d.age % 10 == 0) {
                sp.sendMessage(Text.translatable("msg.cursedtech.barrier_blocks").formatted(Formatting.DARK_RED), true);
            }
            if (d.age % 4 == 0) Tech.particle(w, ParticleTypes.ENCHANTED_HIT, c.add(n.multiply(r)), 6, 0.3, 0.05);
        }

        for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, box(c, r + 1.5),
            e -> e.isAlive() && !d.trapped.contains(e.getUuid()) && !exempt(e))) {
            Vec3d off = e.getPos().subtract(c);
            double dist = off.length();
            double half = e.getWidth() * 0.5;
            if (dist >= r + 0.3 + half) continue;
            // only mobs that appeared after the expansion (summons, spawns) count as born inside
            if (!(e instanceof PlayerEntity) && e.age < NEWBORN_AGE && e.age <= d.age + 1) {
                d.trapped.add(e.getUuid());
                continue;
            }
            Vec3d n = dist < 1.0E-4 ? new Vec3d(1, 0, 0) : off.multiply(1.0 / dist);
            Vec3d target = safeSpot(w, e, c.add(n.multiply(r + 0.9 + half)), n);
            place(e, target);
            Vec3d v = e.getVelocity();
            double in = v.dotProduct(n);
            if (in < 0) {
                e.setVelocity(v.subtract(n.multiply(in)));
                e.velocityModified = true;
            }
            if (e instanceof ServerPlayerEntity sp && d.age % 10 == 0) {
                sp.sendMessage(Text.translatable("msg.cursedtech.barrier_outside").formatted(d.type.format), true);
            }
        }
        return changed;
    }

    private static void place(LivingEntity e, Vec3d t) {
        if (e.hasVehicle()) e.stopRiding();
        if (e.hasPassengers()) e.removeAllPassengers(); // a pulled-back mount (Nue) must not carry its rider out
        if (e instanceof ServerPlayerEntity sp) sp.networkHandler.requestTeleport(t.x, t.y, t.z, sp.getYaw(), sp.getPitch());
        else e.requestTeleport(t.x, t.y, t.z);
        e.fallDistance = 0;
    }

    /** Nearest free spot for the entity around target, stepping along step. */
    private static Vec3d safeSpot(ServerWorld w, Entity e, Vec3d target, Vec3d step) {
        for (int s = 0; s <= 6; s++) {
            Vec3d base = target.add(step.multiply(s * 0.5));
            for (int dy = 0; dy <= 3; dy++) {
                Vec3d cand = base.add(0, dy, 0);
                if (w.isSpaceEmpty(e, e.getBoundingBox().offset(cand.subtract(e.getPos())))) return cand;
            }
        }
        return target;
    }

    private static Vec3d intersect(Vec3d a, Vec3d b, Vec3d c, double r) {
        boolean aIn = a.squaredDistanceTo(c) < r * r;
        Vec3d lo = a;
        Vec3d hi = b;
        for (int i = 0; i < 16; i++) {
            Vec3d mid = lo.add(hi).multiply(0.5);
            if ((mid.squaredDistanceTo(c) < r * r) == aIn) lo = mid;
            else hi = mid;
        }
        return lo.add(hi).multiply(0.5);
    }

    private static Box box(Vec3d c, double r) {
        return new Box(c.x - r, c.y - r, c.z - r, c.x + r, c.y + r, c.z + r);
    }

    // ---------------------------------------------------------------- client sync

    private static void broadcast(ServerWorld w) {
        for (ServerPlayerEntity p : w.getPlayers()) syncTo(p, false);
    }

    /** Keeps late-arriving clients on the same scene timeline as players who saw the expansion. */
    private static Vec3d domeMetadata(Domain d) {
        double detail = switch (d.type) {
            case VOID -> d.castYaw;
            case SHRINE -> SHRINE_PULSE_INTERVAL;
            default -> 0;
        };
        return new Vec3d(d.type.ordinal(), d.age, detail);
    }

    private static void syncTo(ServerPlayerEntity p, boolean withFx) {
        if (p instanceof FakePlayer || p.isRemoved()) return;
        ServerWorld w = p.getServerWorld();
        List<DomainStatePayload.Entry> list = new ArrayList<>();
        for (Domain d : ACTIVE) {
            if (d.world != w) continue;
            list.add(new DomainStatePayload.Entry(d.fxId, d.center.x, d.center.y, d.center.z, (float) d.type.radius,
                d.type.ordinal(), d.trapped.contains(p.getUuid()), d.hpFraction()));
            if (withFx) {
                Fx.sendTo(p, Fx.DOME, d.center, domeMetadata(d), d.type.color, (float) d.type.radius,
                    d.remaining(), d.fxId);
            }
        }
        ServerPlayNetworking.send(p, new DomainStatePayload(list, exempt(p)));
    }

    // ---------------------------------------------------------------- sure-hit effects

    private static void tickDomain(Domain d, ServerPlayerEntity owner) {
        ServerWorld w = d.world;
        Random rnd = w.getRandom();
        double r = d.type.radius;
        if (d.age % 3 == 0) {
            for (int i = 0; i < 4; i++) {
                double th = rnd.nextDouble() * Math.PI * 2;
                double ph = rnd.nextDouble() * Math.PI * 0.5;
                double rr = r * (0.3 + rnd.nextDouble() * 0.7);
                Vec3d pos = d.center.add(Math.cos(th) * Math.cos(ph) * rr, Math.sin(ph) * rr, Math.sin(th) * Math.cos(ph) * rr);
                switch (d.type) {
                    case VOID -> Tech.particle(w, rnd.nextBoolean() ? ParticleTypes.END_ROD : ParticleTypes.ELECTRIC_SPARK, pos, 1, 0.1, 0.01);
                    case SHRINE -> Tech.dust(w, 0x8A0010, 1.5f, pos, 1, 0.1);
                    case GARDEN -> Tech.particle(w, ModParticles.SHADOW, pos.subtract(0, pos.y - d.center.y - 0.2, 0), 2, 0.4, 0.02);
                    case SWORDS -> Tech.dust(w, d.type.color, 0.8f, pos, 1, 0.1);
                }
            }
        }
        List<LivingEntity> targets = new ArrayList<>();
        for (UUID id : d.trapped) {
            if (w.getEntity(id) instanceof LivingEntity e && e != owner && e.isAlive() && !Tech.isAlly(owner, e)) targets.add(e);
        }
        switch (d.type) {
            case VOID -> {
                for (LivingEntity e : targets) {
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 10, 10, false, false, false));
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 10, 6, false, false, false));
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.MINING_FATIGUE, 10, 5, false, false, false));
                    if (e instanceof MobEntity m) {
                        m.setTarget(null);
                        m.getNavigation().stop();
                    }
                    e.setVelocity(0, Math.min(0, e.getVelocity().y), 0);
                    e.velocityModified = true;
                    if (d.age % 20 == 0) Tech.hurt(e, owner, 2f);
                }
            }
            case SHRINE -> {
                owner.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 20, 1, false, false, false));
                if (d.age % SHRINE_PULSE_INTERVAL == 0) {
                    Fx.send(w, Fx.DOMAIN_PULSE, d.center, new Vec3d(d.age / SHRINE_PULSE_INTERVAL, 0, 0),
                        d.type.color, 0, 0, d.fxId);
                    // Respects invulnerability frames; armor softens the damage by up to 50%.
                    float base = ModConfig.get().shrineDps * 3f * (SHRINE_PULSE_INTERVAL / 20f);
                    int fx = 0;
                    for (LivingEntity e : targets) {
                        float k = 1f - Math.min(20, e.getArmor()) / 40f;
                        Tech.hurtSustained(e, owner, base * k);
                        if (fx++ < 4) {
                            Vec3d c = e.getPos().add(0, e.getHeight() * 0.5, 0);
                            Fx.send(w, Fx.SLASH, c, new Vec3d(rnd.nextDouble() - 0.5, rnd.nextDouble() - 0.5, rnd.nextDouble() - 0.5),
                                SukunaTechniques.CRIMSON, 1.2f + e.getWidth(), 6, 0);
                        }
                    }
                }
                if (d.age % 3 == 0) {
                    double angle = rnd.nextDouble() * Math.PI * 2;
                    double dist = Math.sqrt(rnd.nextDouble()) * r * 0.9;
                    Vec3d pos = d.center.add(Math.cos(angle) * dist, rnd.nextDouble() * 4, Math.sin(angle) * dist);
                    Fx.send(w, Fx.SLASH, pos, new Vec3d(rnd.nextDouble() - 0.5, rnd.nextDouble() - 0.5, rnd.nextDouble() - 0.5),
                        SukunaTechniques.CRIMSON, 1.5f + rnd.nextFloat() * 2, 6, 0);
                    if (d.age % 9 == 0) {
                        Tech.cutBlocks(w, pos, 1.0, 1.5f, true);
                        Tech.sound(w, pos, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.6f, 1.2f + rnd.nextFloat() * 0.5f);
                    }
                }
            }
            case GARDEN -> {
                owner.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 20, 1, false, false, false));
                owner.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 20, 1, false, false, false));
                for (LivingEntity e : targets) {
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 3, false, false, false));
                    if (d.age % 2 == 0) {
                        Vec3d toward = d.center.subtract(e.getPos()).multiply(1, 0, 1);
                        Vec3d v = e.getVelocity();
                        Vec3d pull = toward.lengthSquared() > 0.36 ? toward.normalize().multiply(0.14) : Vec3d.ZERO;
                        e.setVelocity(v.x * 0.72 + pull.x, v.y, v.z * 0.72 + pull.z);
                        e.velocityModified = true;
                    }
                    if (d.age % 20 == 0) {
                        Tech.hurt(e, owner, 3.3f);
                        Tech.particle(w, ParticleTypes.SQUID_INK, e.getPos().add(0, 0.2, 0), 6, 0.3, 0.02);
                    }
                }
            }
            case SWORDS -> {
                owner.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, 12, 0, false, false, false));
                for (LivingEntity e : targets) {
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 12, 0, false, false, false));
                }
            }
        }
    }
}
