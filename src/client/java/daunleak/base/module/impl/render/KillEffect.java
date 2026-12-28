package daunleak.base.module.impl.render;

import daunleak.base.manager.event_impl.AttackEvent;
import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.manager.event_impl.EventTick;
import daunleak.base.manager.event_impl.WorldLoadEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.preview.ModulePreview;
import daunleak.base.module.api.preview.PreviewContext;
import daunleak.base.module.api.preview.PreviewSettings;
import daunleak.base.module.api.settings.impl.ButtonSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

@ModuleInfo(
        name = "Kill Effect",
        desc = "Эффекты при убийстве игроков",
        category = Category.RENDER
)
public class KillEffect extends Module implements ModulePreview {

    public final ButtonSetting previewButton = PreviewSettings.button(this);
    public final ModeSetting effect = new ModeSetting(this, "Эффект", "Молния", "Кровь", "Взрыв", "Сердце", "Дым");

    private final PreviewSettings previewSettings = PreviewSettings.of(this, 4F, 0F, 2.5F);

    private static final byte DEATH_STATUS = 3;
    private static final long KILL_WINDOW_MS = 6500L;
    private static final long DUPLICATE_WINDOW_MS = 750L;

    private LivingEntity lastTarget;
    private int lastTargetId = -1;
    private long lastAttackTime;
    private int lastSpawnedId = -1;
    private long lastSpawnTime;

    @Override
    protected void onDisable() {
        clearState();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        clearState();
    }

    @Override
    public PreviewSettings previewSettings() {
        return previewSettings;
    }

    @Override
    public boolean previewNeedsDummy() {
        return true;
    }

    @Override
    public void previewSpawn(PreviewContext ctx) {
        LivingEntity target = ctx.dummy();
        if (target != null) {
            killEffect(target);
        } else if (mc.player != null) {
            Vec3d forward = mc.player.getRotationVec(1.0F).multiply(4.0);
            killEffectAt(mc.player.getEntityPos().add(forward.x, 0, forward.z));
        }
    }

    @Override
    public void previewStop() {
        clearState();
    }

    @EventHandler
    public void onAttack(AttackEvent e) {
        if (!(e.getTarget() instanceof LivingEntity living) || living == mc.player) return;

        lastTarget = living;
        lastTargetId = living.getId();
        lastAttackTime = System.currentTimeMillis();
    }

    @EventHandler
    public void onPacket(EventPacket e) {
        if (!(e.getPacket() instanceof EntityStatusS2CPacket packet)) return;
        if (packet.getStatus() != DEATH_STATUS || mc.world == null) return;

        Entity entity = packet.getEntity(mc.world);
        if (entity instanceof LivingEntity living) {
            trySpawn(living);
        }
    }

    @EventHandler
    public void onTick(EventTick e) {
        if (lastTarget == null) return;
        if (System.currentTimeMillis() - lastAttackTime > KILL_WINDOW_MS) {
            lastTarget = null;
            return;
        }

        if (!lastTarget.isAlive() || lastTarget.isRemoved() || lastTarget.getHealth() <= 0.0F) {
            trySpawn(lastTarget);
        }
    }

    private void trySpawn(LivingEntity entity) {
        long now = System.currentTimeMillis();
        if (entity.getId() != lastTargetId || now - lastAttackTime > KILL_WINDOW_MS) return;
        if (lastSpawnedId == entity.getId() && now - lastSpawnTime < DUPLICATE_WINDOW_MS) return;

        if (entity instanceof PlayerEntity) {
            killEffect(entity);
        }

        lastSpawnedId = entity.getId();
        lastSpawnTime = now;
        lastTarget = null;
    }

    private void killEffect(LivingEntity entity) {
        if (entity == null || mc.player == null || mc.world == null) return;
        killEffectAt(entity.getEntityPos());
    }

    private void killEffectAt(Vec3d pos) {
        if (pos == null || mc.player == null || mc.world == null) return;

        BlockPos blockPos = BlockPos.ofFloored(pos.x, pos.y, pos.z);

        switch (effect.getValue()) {
            case "Молния":
                LightningEntity lightning = new LightningEntity(EntityType.LIGHTNING_BOLT, mc.world);
                lightning.setPosition(pos.x, pos.y, pos.z);
                lightning.setCosmetic(true);
                mc.world.addEntity(lightning);
                mc.player.playSound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 5.0F, 1.0F);
                break;

            case "Кровь":
                mc.world.syncWorldEvent(2001, blockPos, Block.getRawIdFromState(Blocks.REDSTONE_BLOCK.getDefaultState()));
                break;

            case "Взрыв":
                if (mc.particleManager != null) {
                    for (int i = 0; i < 30; i++) {
                        mc.particleManager.addParticle(ParticleTypes.EXPLOSION,
                                pos.x + (Math.random() - 0.5) * 3.0,
                                pos.y + Math.random() * 2.0,
                                pos.z + (Math.random() - 0.5) * 3.0,
                                (Math.random() - 0.5) * 0.2, Math.random() * 0.2, (Math.random() - 0.5) * 0.2);
                    }
                }
                mc.player.playSound(SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1.0F, 1.0F);
                break;

            case "Сердце":
                if (mc.particleManager != null) {
                    for (int i = 0; i < 20; i++) {
                        mc.particleManager.addParticle(ParticleTypes.HEART,
                                pos.x + (Math.random() - 0.5) * 2.0,
                                pos.y + Math.random() * 2.0,
                                pos.z + (Math.random() - 0.5) * 2.0,
                                0.0, 0.1, 0.0);
                    }
                }
                mc.player.playSound(SoundEvents.ENTITY_PLAYER_LEVELUP, 0.5F, 1.5F);
                break;

            case "Дым":
                if (mc.particleManager != null) {
                    for (int i = 0; i < 50; i++) {
                        mc.particleManager.addParticle(ParticleTypes.LARGE_SMOKE,
                                pos.x + (Math.random() - 0.5) * 3.0,
                                pos.y + Math.random() * 2.0,
                                pos.z + (Math.random() - 0.5) * 3.0,
                                (Math.random() - 0.5) * 0.05, Math.random() * 0.1, (Math.random() - 0.5) * 0.05);
                    }
                }
                mc.player.playSound(SoundEvents.BLOCK_FIRE_EXTINGUISH, 1.0F, 1.0F);
                break;
        }
    }

    private void clearState() {
        lastTarget = null;
        lastTargetId = -1;
        lastSpawnedId = -1;
    }
}
