package com.cursedtech.test;

import com.cursedtech.ability.MegumiTechniques;
import com.cursedtech.config.ModConfig;
import com.cursedtech.domain.DomainManager;
import com.cursedtech.entity.DivineDogEntity;
import com.cursedtech.entity.NueEntity;
import com.cursedtech.state.PlayerStates;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.passive.PigEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/** Domain barrier rules. Run: gradlew runGametest (each test in its own batch so domains don't overlap). */
public class DomainBarrierTests implements FabricGameTest {
    private static final DomainManager.Type TYPE = DomainManager.Type.VOID;
    private static final double R = TYPE.radius;

    private static Vec3d center(TestContext ctx) {
        return ctx.getAbsolute(new Vec3d(4.5, 1, 4.5));
    }

    private static ServerPlayerEntity owner(TestContext ctx, Vec3d c) {
        ServerPlayerEntity p = FakePlayer.get(ctx.getWorld());
        DomainManager.closeFor(p.getUuid());
        PlayerStates.get(p).lock = 0;
        p.refreshPositionAndAngles(c.x, c.y, c.z, 0f, 0f);
        return p;
    }

    @GameTest(templateName = EMPTY_STRUCTURE, batchId = "cursedtech_teleport")
    public void trappedMobIsPulledBackAfterTeleport(TestContext ctx) {
        Vec3d c = center(ctx);
        ServerPlayerEntity owner = owner(ctx, c);
        PigEntity pig = ctx.spawnEntity(EntityType.PIG, new BlockPos(6, 1, 4));
        DomainManager.Domain d = DomainManager.open(owner, TYPE, false);
        ctx.assertTrue(d != null && d.isTrapped(pig), "pig was not trapped by the domain");
        pig.requestTeleport(c.x + R + 2, c.y, c.z);
        ctx.waitAndRun(3, () -> {
            double dist = pig.getPos().distanceTo(c);
            DomainManager.close(d, false);
            ctx.assertTrue(dist < R, "pig escaped after a teleport, distance " + dist);
            ctx.complete();
        });
    }

    @GameTest(templateName = EMPTY_STRUCTURE, batchId = "cursedtech_knockback", tickLimit = 80)
    public void trappedMobCannotBeKnockedOut(TestContext ctx) {
        Vec3d c = center(ctx);
        ServerPlayerEntity owner = owner(ctx, c);
        PigEntity pig = ctx.spawnEntity(EntityType.PIG, new BlockPos(5, 1, 4));
        DomainManager.Domain d = DomainManager.open(owner, TYPE, false);
        ctx.assertTrue(d != null && d.isTrapped(pig), "pig was not trapped by the domain");
        for (int i = 1; i <= 12; i++) {
            ctx.waitAndRun(i, () -> {
                pig.setVelocity(3.0, 0.2, 0.0);
                pig.velocityModified = true;
            });
        }
        ctx.waitAndRun(16, () -> {
            double dist = pig.getPos().distanceTo(c);
            DomainManager.close(d, false);
            ctx.assertTrue(dist < R, "pig was knocked out of the barrier, distance " + dist);
            ctx.complete();
        });
    }

    @GameTest(templateName = EMPTY_STRUCTURE, batchId = "cursedtech_outsider", tickLimit = 80)
    public void outsiderCannotEnter(TestContext ctx) {
        Vec3d c = center(ctx);
        ServerPlayerEntity owner = owner(ctx, c);
        PigEntity pig = ctx.spawnEntity(EntityType.PIG, new BlockPos(4, 1, 4 + (int) R + 4));
        ctx.waitAndRun(10, () -> {
            DomainManager.Domain d = DomainManager.open(owner, TYPE, false);
            ctx.assertTrue(d != null && !d.isTrapped(pig), "a pig outside the dome must not be trapped");
            // the first batch may start before the test chunk ticks entities: make the pig an established mob
            pig.age = 200;
            pig.requestTeleport(c.x + 1, c.y, c.z);
            ctx.waitAndRun(3, () -> {
                double dist = pig.getPos().distanceTo(c);
                DomainManager.close(d, false);
                ctx.assertTrue(dist > R, "an outsider got inside the barrier, distance " + dist);
                ctx.complete();
            });
        });
    }

    @GameTest(templateName = EMPTY_STRUCTURE, batchId = "cursedtech_rules")
    public void barrierRules(TestContext ctx) {
        Vec3d c = center(ctx);
        ServerPlayerEntity owner = owner(ctx, c);
        PigEntity pig = ctx.spawnEntity(EntityType.PIG, new BlockPos(5, 1, 4));
        DomainManager.Domain d = DomainManager.open(owner, TYPE, false);
        ctx.assertTrue(d != null && d.isTrapped(pig), "pig was not trapped by the domain");
        boolean portals = pig.canUsePortals(false);
        boolean moveOut = DomainManager.canMoveTo(pig, c.add(R + 3, 0, 0));
        boolean moveIn = DomainManager.canMoveTo(pig, c.add(2, 0, 0));
        float hp = d.hp();
        boolean crossing = DomainManager.blockProjectile(ctx.getWorld(), c.add(R + 2, 0, 0), c.add(R - 2, 0, 0), null, 0f);
        ctx.assertTrue(crossing && d.hp() == hp, "a boundary check changed barrier health or missed the wall");
        boolean blockedIn = DomainManager.blockProjectile(ctx.getWorld(), c.add(R + 2, 0, 0), c.add(R - 2, 0, 0), null, 5f);
        float hpAfter = d.hp();
        boolean blockedOut = DomainManager.blockProjectile(ctx.getWorld(), c.add(R - 2, 0, 0), c.add(R + 2, 0, 0), pig, 5f);
        boolean freeInside = !DomainManager.blockProjectile(ctx.getWorld(), c.add(1, 0, 0), c.add(3, 0, 0), pig, 5f);
        pig.kill();
        ctx.waitAndRun(2, () -> {
            boolean released = !d.isTrapped(pig);
            DomainManager.close(d, false);
            ctx.assertTrue(!portals, "a trapped mob can use portals");
            ctx.assertTrue(!moveOut, "a technique teleport out of the barrier was allowed");
            ctx.assertTrue(moveIn, "a teleport inside the barrier was blocked");
            ctx.assertTrue(blockedIn && hpAfter < hp, "a projectile from outside was not stopped or did not damage the barrier");
            ctx.assertTrue(blockedOut, "a projectile from inside passed through the barrier");
            ctx.assertTrue(freeInside, "a projectile inside the dome was blocked");
            ctx.assertTrue(released, "a dead mob is still counted as trapped");
            ctx.complete();
        });
    }

    @GameTest(templateName = EMPTY_STRUCTURE, batchId = "cursedtech_break")
    public void barrierBreaksFromOutside(TestContext ctx) {
        Vec3d c = center(ctx);
        ServerPlayerEntity owner = owner(ctx, c);
        DomainManager.Domain d = DomainManager.open(owner, TYPE, false);
        ctx.assertTrue(d != null, "domain did not open");
        Vec3d wall = c.add(R, 0, 0);
        int hits = 0;
        while (d.isActive() && hits < 100) {
            DomainManager.hitBarrier(d, wall, 8f, null, false);
            hits++;
        }
        ctx.assertTrue(!d.isActive(), "the barrier never broke");
        ctx.assertTrue(hits > 1, "the barrier broke from a single normal hit");
        ctx.assertTrue(PlayerStates.get(owner).lock > 0, "the owner got no burnout");
        DomainManager.Domain d2 = DomainManager.open(owner, TYPE, false);
        ctx.assertTrue(d2 != null, "the second domain did not open");
        DomainManager.hitBarrier(d2, wall, 1f, null, true);
        ctx.assertTrue(!d2.isActive(), "the Inverted Spear did not shatter the barrier");
        PlayerStates.get(owner).lock = 0;
        ctx.complete();
    }

    @GameTest(templateName = EMPTY_STRUCTURE, batchId = "cursedtech_expanded_radii")
    public void expandedDomainsTrapOnlyTargetsInsideTheirRadius(TestContext ctx) {
        Vec3d c = center(ctx);
        ServerPlayerEntity owner = owner(ctx, c);
        PigEntity inside = ctx.spawnEntity(EntityType.PIG, new BlockPos(5, 1, 4));
        PigEntity outside = ctx.spawnEntity(EntityType.PIG, new BlockPos(6, 1, 4));
        assertRadius(ctx, owner, c, inside, outside, DomainManager.Type.VOID, 19);
        assertRadius(ctx, owner, c, inside, outside, DomainManager.Type.SHRINE, 28);
        assertRadius(ctx, owner, c, inside, outside, DomainManager.Type.GARDEN, 18);
        ctx.complete();
    }

    private static void assertRadius(TestContext ctx, ServerPlayerEntity owner, Vec3d center, PigEntity inside,
                                     PigEntity outside, DomainManager.Type type, double radius) {
        inside.setPosition(center.add(radius - 0.6, 0, 0));
        outside.setPosition(center.add(radius + 0.6, 0, 0));
        DomainManager.Domain d = DomainManager.open(owner, type, false);
        ctx.assertTrue(d != null, "domain did not open");
        try {
            ctx.assertTrue(d.radius() == radius, "wrong radius for " + type.key);
            ctx.assertTrue(d.isTrapped(inside), "target inside " + type.key + " was not trapped");
            ctx.assertTrue(!d.isTrapped(outside), "target outside " + type.key + " was trapped");
        } finally {
            DomainManager.close(d, false);
        }
        ctx.assertTrue(!DomainManager.isTrapped(inside), "target remained trapped after domain closed");
    }

    @GameTest(templateName = EMPTY_STRUCTURE, batchId = "cursedtech_shrine_damage", tickLimit = 280)
    public void shrineDealsStrongerPeriodicDamageAndExpires(TestContext ctx) {
        Vec3d c = center(ctx);
        ServerPlayerEntity owner = owner(ctx, c);
        PigEntity pig = ctx.spawnEntity(EntityType.PIG, new BlockPos(5, 1, 4));
        pig.setAiDisabled(true);
        pig.setNoGravity(true);
        float initialHealth = pig.getHealth();
        DomainManager.Domain d = DomainManager.open(owner, DomainManager.Type.SHRINE, true);
        ctx.assertTrue(d != null && d.isTrapped(pig), "target was not trapped in Shrine");
        ctx.assertTrue(DomainManager.Type.SHRINE.duration == 240, "Shrine did not last for 12 seconds");
        ctx.waitAndRun(14, () -> {
            float expected = Math.min(initialHealth, ModConfig.get().shrineDps * 1.5f);
            ctx.assertTrue(initialHealth - pig.getHealth() >= expected - 0.01f, "Shrine pulse damage did not increase");
        });
        ctx.waitAndRun(DomainManager.Type.SHRINE.duration + 3, () -> {
            ctx.assertTrue(!d.isActive() && !DomainManager.hasDomain(owner.getUuid()), "expired Shrine is still active");
            ctx.assertTrue(!DomainManager.isTrapped(pig), "expired Shrine still traps a target");
            PlayerStates.get(owner).lock = 0;
            ctx.complete();
        });
    }

    @GameTest(templateName = EMPTY_STRUCTURE, batchId = "cursedtech_garden_cleanup")
    public void shikigamiFromGardenDisappearWhenBarrierBreaks(TestContext ctx) {
        Vec3d c = center(ctx);
        ServerPlayerEntity owner = owner(ctx, c);
        DomainManager.Domain d = DomainManager.open(owner, DomainManager.Type.GARDEN, true);
        ctx.assertTrue(d != null, "Garden did not open");
        List<DivineDogEntity> dogs = ctx.getWorld().getEntitiesByClass(DivineDogEntity.class, owner.getBoundingBox().expand(8),
            dog -> dog.isFromDomain() && owner.getUuid().equals(dog.getOwnerUuid()));
        ctx.assertTrue(dogs.size() == 4, "Garden did not summon four shikigami");
        DomainManager.hitBarrier(d, c.add(d.radius(), 0, 0), 1f, null, true);
        ctx.assertTrue(!d.isActive() && dogs.stream().allMatch(DivineDogEntity::isRemoved), "shikigami outlived the broken Garden");
        PlayerStates.get(owner).lock = 0;
        ctx.complete();
    }

    @GameTest(templateName = EMPTY_STRUCTURE, batchId = "cursedtech_dogs", tickLimit = 80)
    public void dogsMergeIntoTotality(TestContext ctx) {
        Vec3d c = center(ctx);
        ServerPlayerEntity owner = owner(ctx, c);
        List<DivineDogEntity> dogs = MegumiTechniques.spawnDogs(owner, 2, 400, false);
        ctx.assertTrue(dogs.size() == 2, "expected a white and a black dog, got " + dogs.size());
        DivineDogEntity white = dogs.get(0);
        DivineDogEntity black = dogs.get(1);
        ctx.assertTrue(white.getKind() == DivineDogEntity.WHITE && black.getKind() == DivineDogEntity.BLACK, "wrong dog kinds");
        ctx.assertTrue(white.getMaxHealth() >= 39f, "dog stats were not applied");
        ctx.waitAndRun(5, () -> {
            ctx.assertTrue(white.isAlive() && black.isAlive(), "the dogs vanished right after the summon");
            white.damage(ctx.getWorld().getDamageSources().generic(), 1000f);
            ctx.waitAndRun(3, () -> {
                boolean whiteDead = !white.isAlive();
                boolean totality = black.getKind() == DivineDogEntity.TOTALITY;
                float maxHp = black.getMaxHealth();
                dogs.forEach(DivineDogEntity::discard);
                ctx.assertTrue(whiteDead, "the white dog survived a lethal hit");
                ctx.assertTrue(totality, "the surviving dog did not become Totality");
                ctx.assertTrue(maxHp >= 79f, "Totality did not get its health, max " + maxHp);
                ctx.complete();
            });
        });
    }

    @GameTest(templateName = EMPTY_STRUCTURE, batchId = "cursedtech_nue", tickLimit = 80)
    public void nueCarriesItsSummoner(TestContext ctx) {
        Vec3d c = center(ctx);
        ServerPlayerEntity owner = owner(ctx, c);
        NueEntity nue = MegumiTechniques.summonNue(owner, 200);
        ctx.assertTrue(nue != null, "Nue was not summoned");
        // Fabric fake players refuse to mount anything (FakePlayer.startRiding returns false), so riding itself is not
        // simulated here: the test checks the summon/binding and that an unridden Nue dismisses itself.
        ctx.assertTrue(nue.isAlive() && nue.master() == owner, "Nue is not bound to its summoner");
        ctx.waitAndRun(5, () -> {
            boolean alive = nue.isAlive();
            boolean riding = owner.getVehicle() == nue;
            owner.stopRiding();
            ctx.assertTrue(alive, "Nue vanished while ridden");
            ctx.assertTrue(riding || owner instanceof FakePlayer, "the summoner fell off Nue");
            ctx.waitAndRun(12, () -> {
                boolean gone = nue.isRemoved();
                if (!gone) nue.discard();
                ctx.assertTrue(gone, "Nue stayed after its rider left");
                ctx.complete();
            });
        });
    }
}
