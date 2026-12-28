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
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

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
            Vec3 forward = mc.player.getViewVector(1.0F).scale(4.0);
            killEffectAt(mc.player.position().add(forward.x, 0, forward.z));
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
        if (!(e.getPacket() instanceof ClientboundEntityEventPacket packet)) return;
        if (packet.getEventId() != DEATH_STATUS || mc.level == null) return;

        Entity entity = packet.getEntity(mc.level);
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

        if (entity instanceof Player) {
            killEffect(entity);
        }

        lastSpawnedId = entity.getId();
        lastSpawnTime = now;
        lastTarget = null;
    }

    private void killEffect(LivingEntity entity) {
        if (entity == null || mc.player == null || mc.level == null) return;
        killEffectAt(entity.position());
    }

    private void killEffectAt(Vec3 pos) {
        if (pos == null || mc.player == null || mc.level == null) return;

        BlockPos blockPos = BlockPos.containing(pos.x, pos.y, pos.z);

        switch (effect.getValue()) {
            case "Молния":
                LightningBolt lightning = new LightningBolt(net.minecraft.world.entity.EntityTypes.LIGHTNING_BOLT, mc.level);
                lightning.setPos(pos.x, pos.y, pos.z);
                lightning.setVisualOnly(true);
                mc.level.addEntity(lightning);
                mc.player.playSound(SoundEvents.LIGHTNING_BOLT_THUNDER, 5.0F, 1.0F);
                break;

            case "Кровь":
                mc.level.levelEvent(2001, blockPos, Block.getId(Blocks.REDSTONE_BLOCK.defaultBlockState()));
                break;

            case "Взрыв":
                if (mc.particleEngine != null) {
                    for (int i = 0; i < 30; i++) {
                        mc.particleEngine.createParticle(ParticleTypes.EXPLOSION,
                                pos.x + (Math.random() - 0.5) * 3.0,
                                pos.y + Math.random() * 2.0,
                                pos.z + (Math.random() - 0.5) * 3.0,
                                (Math.random() - 0.5) * 0.2, Math.random() * 0.2, (Math.random() - 0.5) * 0.2);
                    }
                }
                mc.player.playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.0F, 1.0F);
                break;

            case "Сердце":
                if (mc.particleEngine != null) {
                    for (int i = 0; i < 20; i++) {
                        mc.particleEngine.createParticle(ParticleTypes.HEART,
                                pos.x + (Math.random() - 0.5) * 2.0,
                                pos.y + Math.random() * 2.0,
                                pos.z + (Math.random() - 0.5) * 2.0,
                                0.0, 0.1, 0.0);
                    }
                }
                mc.player.playSound(SoundEvents.PLAYER_LEVELUP, 0.5F, 1.5F);
                break;

            case "Дым":
                if (mc.particleEngine != null) {
                    for (int i = 0; i < 50; i++) {
                        mc.particleEngine.createParticle(ParticleTypes.LARGE_SMOKE,
                                pos.x + (Math.random() - 0.5) * 3.0,
                                pos.y + Math.random() * 2.0,
                                pos.z + (Math.random() - 0.5) * 3.0,
                                (Math.random() - 0.5) * 0.05, Math.random() * 0.1, (Math.random() - 0.5) * 0.05);
                    }
                }
                mc.player.playSound(SoundEvents.FIRE_EXTINGUISH, 1.0F, 1.0F);
                break;
        }
    }

    private void clearState() {
        lastTarget = null;
        lastTargetId = -1;
        lastSpawnedId = -1;
    }
}
