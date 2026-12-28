package daunleak.base.module.impl.render;

import com.mojang.blaze3d.vertex.PoseStack;
import daunleak.base.manager.event_impl.EventRender3D;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.module.impl.render.pets.DogBrain;
import daunleak.base.module.impl.render.pets.DogModel;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.Lightmap;
import daunleak.base.utils.render.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

@ModuleInfo(
        name = "Taksa",
        desc = "Забавная модель таксы",
        category = Category.RENDER
)
public class Taksa extends Module {

    private final DogBrain brain = new DogBrain();
    private final DogModel model = new DogModel();

    @Override
    public void onEnable() {
        super.onEnable();
        if (mc.player != null) {
            this.brain.setEntity(mc.player);
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.brain.reset();
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.level != null) {
            this.brain.setEntity(mc.player);

            LivingEntity currentTarget = null;
            LivingEntity auraTarget = AttackAura.target;
            if (auraTarget != null && auraTarget.isAlive() && !auraTarget.isRemoved() && auraTarget != mc.player) {
                currentTarget = auraTarget;
            } else if (mc.options.keyAttack.isDown() && mc.crosshairPickEntity instanceof LivingEntity living && living.isAlive() && !living.isRemoved() && living != mc.player) {
                currentTarget = living;
            }

            this.brain.setAttackTarget(currentTarget);
            this.brain.onUpdate();
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (mc.player != null && mc.level != null) {
            float tickDelta = event.getTickDelta();
            Vec3 dogWorldPos = this.brain.getPos(tickDelta);
            Camera camera = event.getCamera() != null ? event.getCamera() : mc.gameRenderer.mainCamera();
            Vec3 cam = camera.position();
            PoseStack ms = event.getMatrixStack();
            ms.pushPose();
            ms.translate(dogWorldPos.x - cam.x, dogWorldPos.y - cam.y, dogWorldPos.z - cam.z);
            float age = mc.player.tickCount + tickDelta;
            this.model.setRotationAngles(age, this.brain, tickDelta);
            BlockPos lightPos = BlockPos.containing(dogWorldPos);
            int light = net.minecraft.util.LightCoordsUtil.pack(
                mc.level.getBrightness(LightLayer.BLOCK, lightPos),
                mc.level.getBrightness(LightLayer.SKY, lightPos)
            );
            MultiBufferSource.BufferSource vcp = MultiBufferSource.current();
            this.model.render(ms, vcp, this.brain, light);
            vcp.endBatch();
            ms.popPose();
        }
    }

    public DogBrain getBrain() {
        return brain;
    }

    public DogModel getModel() {
        return model;
    }
}
