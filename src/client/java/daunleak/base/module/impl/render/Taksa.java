package daunleak.base.module.impl.render;

import daunleak.base.manager.event_impl.EventRender3D;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.module.impl.render.pets.DogBrain;
import daunleak.base.module.impl.render.pets.DogModel;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;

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
        if (mc.player != null && mc.world != null) {
            this.brain.setEntity(mc.player);

            LivingEntity currentTarget = null;
            LivingEntity auraTarget = AttackAura.target;
            if (auraTarget != null && auraTarget.isAlive() && !auraTarget.isRemoved() && auraTarget != mc.player) {
                currentTarget = auraTarget;
            } else if (mc.options.attackKey.isPressed() && mc.targetedEntity instanceof LivingEntity living && living.isAlive() && !living.isRemoved() && living != mc.player) {
                currentTarget = living;
            }

            this.brain.setAttackTarget(currentTarget);
            this.brain.onUpdate();
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (mc.player != null && mc.world != null) {
            float tickDelta = event.getTickDelta();
            Vec3d dogWorldPos = this.brain.getPos(tickDelta);
            Camera camera = event.getCamera() != null ? event.getCamera() : mc.gameRenderer.getCamera();
            Vec3d cam = camera.getCameraPos();
            MatrixStack ms = event.getMatrixStack();
            ms.push();
            ms.translate(dogWorldPos.x - cam.x, dogWorldPos.y - cam.y, dogWorldPos.z - cam.z);
            float age = mc.player.age + tickDelta;
            this.model.setRotationAngles(age, this.brain, tickDelta);
            BlockPos lightPos = BlockPos.ofFloored(dogWorldPos);
            int light = LightmapTextureManager.pack(
                mc.world.getLightLevel(LightType.BLOCK, lightPos),
                mc.world.getLightLevel(LightType.SKY, lightPos)
            );
            VertexConsumerProvider.Immediate vcp = mc.getBufferBuilders().getEntityVertexConsumers();
            this.model.render(ms, vcp, this.brain, light);
            vcp.draw();
            ms.pop();
        }
    }

    public DogBrain getBrain() {
        return brain;
    }

    public DogModel getModel() {
        return model;
    }
}
