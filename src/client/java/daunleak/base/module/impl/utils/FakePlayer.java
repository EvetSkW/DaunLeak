package daunleak.base.module.impl.utils;

import com.mojang.authlib.GameProfile;
import daunleak.base.Client;
import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.manager.event_impl.EventRender3D;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.impl.render.Particles;
import daunleak.base.module.impl.render.TotemGhost;
import daunleak.base.utils.math.MathUtil;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.monster.*;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.animal.equine.ZombieHorse;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Endermite;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.skeleton.Stray;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.minecraft.world.entity.monster.spider.CaveSpider;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Drowned;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;
import java.util.UUID;

@ModuleInfo(
        name = "Fake Player",
        desc = "Спавнит тренировочного фейк-игрока",
        category = Category.OTHER
)
public class FakePlayer extends Module {
    public static RemotePlayer fakePlayer;

    private int fakeRegenTicks = 0;
    private long lastSoundTime = 0;

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.player == null || mc.level == null || fakePlayer == null) return;

        fakePlayer.setYRot(0);
        fakePlayer.setXRot(0);
        fakePlayer.setYHeadRot(0);
        fakePlayer.setYBodyRot(0);

        fakePlayer.setMainArm(mc.player.getMainArm());

        if (fakeRegenTicks > 0) {
            fakeRegenTicks--;
            if (fakeRegenTicks % 20 == 0) {
                fakePlayer.setHealth(
                        Math.min(fakePlayer.getHealth() + 1.0F, 20.0F)
                );
            }
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (mc.player == null || mc.level == null || fakePlayer == null) return;

        if (!event.isSend()) return;

        if (event.getPacket() instanceof ServerboundAttackPacket packet && packet.entityId() == fakePlayer.getId()) {
            handleAttack();
        }

        if (event.getPacket() instanceof ClientboundExplodePacket explosion) {
            handleExplosion(explosion);
        }
    }

    private void handleAttack() {
        if (mc.player.distanceToSqr(fakePlayer) > 36) return;

        float damage = calculateDamage(mc.player, fakePlayer);

        long currentTime = System.currentTimeMillis();
        if (currentTime - lastSoundTime >= 100) {
            boolean crit =
                    mc.player.getDeltaMovement().y < -0.08
                            && !mc.player.onGround()
                            && !mc.player.isSprinting();
            mc.player.playSound(
                    crit
                            ? SoundEvents.PLAYER_ATTACK_CRIT
                            : SoundEvents.PLAYER_ATTACK_STRONG,
                    1.0F,
                    1.0F
            );
            lastSoundTime = currentTime;
        }

        applyFakeDamage(fakePlayer, damage  );
    }

    private float calculateDamage(Player attacker, LivingEntity target) {

        ItemStack weapon = attacker.getMainHandItem();

        double base = attacker.getAttributeValue(Attributes.ATTACK_DAMAGE);

        float cooled = attacker.getAttackStrengthScale(0.5f);
        float damage = (float) (base * (0.2F + cooled * cooled * 0.8F));

        boolean crit =
                attacker.getDeltaMovement().y < -0.08D &&
                        !attacker.onGround() &&
                        !attacker.isSprinting();

        if (crit) {
            damage *= 1.5F;
        }

        RegistryAccess registryManager = attacker.level().registryAccess();
        var enchantmentRegistry = registryManager.lookupOrThrow(Registries.ENCHANTMENT);

        int sharp = enchantmentRegistry.get(Enchantments.SHARPNESS.identifier())
                .map(entry -> EnchantmentHelper.getItemEnchantmentLevel(entry, weapon))
                .orElse(0);
        if (sharp > 0) {
            float sharpBonus = 0.5F + 0.5F * sharp;
            damage += sharpBonus;
        }

        int smite = enchantmentRegistry.get(Enchantments.SMITE.identifier())
                .map(entry -> EnchantmentHelper.getItemEnchantmentLevel(entry, weapon))
                .orElse(0);
        if (smite > 0 && isUndead(target)) {
            float smiteBonus = 2.5F * smite;
            damage += smiteBonus;
        }

        int bane = enchantmentRegistry.get(Enchantments.BANE_OF_ARTHROPODS.identifier())
                .map(entry -> EnchantmentHelper.getItemEnchantmentLevel(entry, weapon))
                .orElse(0);
        if (bane > 0 && isArthropod(target)) {
            float baneBonus = 2.5F * bane;
            damage += baneBonus;
        }

        return damage;
    }

    private boolean isUndead(Entity e) {
        return e instanceof Zombie
                || e instanceof Skeleton
                || e instanceof WitherSkeleton
                || e instanceof WitherBoss
                || e instanceof Zoglin
                || e instanceof ZombieHorse
                || e instanceof ZombieVillager
                || e instanceof Husk
                || e instanceof Stray
                || e instanceof Drowned
                || e instanceof Phantom;
    }

    private boolean isArthropod(Entity e) {
        return e instanceof Spider
                || e instanceof CaveSpider
                || e instanceof Silverfish
                || e instanceof Endermite
                || e instanceof Bee;
    }

    private void applyFakeDamage(RemotePlayer target, float damage) {
        float absorption = target.getAbsorptionAmount();

        if (absorption > 0) {
            float used = Math.min(absorption, damage);
            target.setAbsorptionAmount(absorption - used);
            damage -= used;
        }

        if (damage > 0) {
            float oldHealth = target.getHealth();
            float newHealth = Math.max(target.getHealth() - damage, 0.5F);
            target.setHealth(newHealth);
        }

        target.hurtTime = 10;
        target.setInvulnerableTime(10);

        if (!target.hasEffect(MobEffects.REGENERATION) ||
                target.getEffect(MobEffects.REGENERATION).getDuration() < 100) {
            target.addEffect(
                    new MobEffectInstance(MobEffects.REGENERATION, 900, 1)
            );
        }

        if (!target.hasEffect(MobEffects.ABSORPTION) ||
                target.getEffect(MobEffects.ABSORPTION).getDuration() < 20) {
            target.addEffect(
                    new MobEffectInstance(MobEffects.ABSORPTION, 100, 1)
            );
        }

        if (target.getHealth() <= 1.0F
                && target.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) {

            triggerTotem(target);
        }
    }

    private void triggerTotem(RemotePlayer target) {
        mc.player.playSound(
                SoundEvents.TOTEM_USE,
                1.0F,
                1.0F
        );

        TotemGhost totemGhost = Client.get().moduleManager().get(TotemGhost.class);
        if (totemGhost != null) {
            totemGhost.spawnGhost(target);
        }

        Particles particles = Client.get().moduleManager().get(Particles.class);

        if(particles.totem.getValue()) {
            for (int i = 0; i < particles.onTtSizs.getValue() ; i++) {
                double angle = MathUtil.randomValue(0, Math.PI * 2);
                double speedXZ = MathUtil.randomValue(2.5, 4.0);
                double motionX = Math.cos(angle) * speedXZ;
                double motionZ = Math.sin(angle) * speedXZ;
                double motionY = MathUtil.randomValue(0.0, target.getBbHeight() / 2);

                particles.spawnParticleTotem(particles.totemParticles, new Vec3(target.getX() + MathUtil.randomValue(-0.2, 0.2),
                        target.getY() + MathUtil.randomValue(0.1F, target.getBbHeight()),
                        target.getZ() + MathUtil.randomValue(-0.2, 0.2)), new Vec3(motionX, motionY, motionZ));
            }
        } else {
            mc.particleEngine.createTrackingEmitter(
                    target,
                    ParticleTypes.TOTEM_OF_UNDYING,
                    30
            );

        }

        target.removeAllEffects();
        target.setHealth(4.0F);
        target.setAbsorptionAmount(12.0F);

        fakeRegenTicks = 1400;
    }

    private void handleExplosion(ClientboundExplodePacket explosion) {

        Vec3 expPos = explosion.center();
        double dist = fakePlayer.position().distanceTo(expPos);

        if (dist > 11.0) return;

        float damage = (float) ((1.0 - dist / 11.0) * 12.0F) ;

        applyFakeDamage(fakePlayer, damage);

        mc.player.playSound(
                SoundEvents.GENERIC_EXPLODE.value(),
                0.7F,
                1.0F
        );
    }

    public void onToggled(boolean active) {
        if (mc.player == null || mc.level == null) return;

        if (!active) {
            if (fakePlayer != null) {
                fakePlayer.discard();
                fakePlayer = null;
            }
            return;
        }

        GameProfile profile = new GameProfile(
                UUID.fromString("32d0a964-137a-2c03-7cc9-df6700000000"),
                "Мама пионера и спукикета"
        );

        fakePlayer = new RemotePlayer(mc.level, profile);

        fakePlayer.snapTo(
                mc.player.getX(),
                mc.player.getY(),
                mc.player.getZ(),
                mc.player.getYRot(),
                mc.player.getXRot()
        );

        fakePlayer.setItemInHand(
                InteractionHand.MAIN_HAND,
                new ItemStack(Items.NETHERITE_SWORD)
        );

        fakePlayer.setItemInHand(
                InteractionHand.OFF_HAND,
                new ItemStack(Items.TOTEM_OF_UNDYING)
        );

        fakePlayer.setHealth(20.0F);
        fakePlayer.setAbsorptionAmount(0);

        mc.level.addEntity(fakePlayer);
    }

    @Override
    public void onEnable() {
        onToggled(true);
        super.onEnable();
    }

    @Override
    public void onDisable() {
        onToggled(false);
        super.onDisable();
    }
}