package daunleak.base.module.impl.movement;

import daunleak.base.manager.event_impl.CameraPositionEvent;
import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.manager.event_impl.InputEvent;
import daunleak.base.manager.event_impl.MoveEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.utils.math.MathUtil;
import net.minecraft.client.CameraType;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.world.phys.Vec3;

@ModuleInfo(
        name = "Free Camera",
        desc = "Камера свободного полёта",
        category = Category.MOVEMENT
)
public class FreeCamera extends Module {

    public Vec3 pos, prevPos;

    @Override
    public void onEnable() {
        prevPos = pos = new Vec3(mc.getEntityRenderDispatcher().camera.position().toVector3f());
        super.onEnable();
    }

    @EventHandler
    public void onPacket(EventPacket e) {
        switch (e.getPacket()) {
            case ClientboundRespawnPacket respawn -> setEnabled(false);
            case ClientboundLoginPacket join -> setEnabled(false);
            default -> {}
        }
    }

    @EventHandler
    public void onMove(MoveEvent e) {

        e.setMovement(Vec3.ZERO);

    }

    @EventHandler
    public void onInput(InputEvent e) {
        float speed = 1.5F;
        double[] motion = calculateDirection(e.forward(), e.sideways(), speed);

        prevPos = pos;
        pos = pos.add(motion[0], e.getInput().jump() ? speed : e.getInput().shift() ? -speed : 0, motion[1]);

        e.inputNone();
    }

    public double[] calculateDirection(float forward, float sideways, double distance) {
        float yaw = mc.player.getYRot();
        if (forward != 0.0f) {
            if (sideways > 0.0f) {
                yaw += (forward > 0.0f) ? -45 : 45;
            } else if (sideways < 0.0f) {
                yaw += (forward > 0.0f) ? 45 : -45;
            }
            sideways = 0.0f;
            forward = (forward > 0.0f) ? 1.0f : -1.0f;
        }

        double sinYaw = Math.sin(Math.toRadians(yaw + 90.0f));
        double cosYaw = Math.cos(Math.toRadians(yaw + 90.0f));
        double xMovement = forward * distance * cosYaw + sideways * distance * sinYaw;
        double zMovement = forward * distance * sinYaw - sideways * distance * cosYaw;

        return new double[]{xMovement, zMovement};
    }
    @EventHandler
    public void onCameraPosition(CameraPositionEvent e) {
        e.setPos(MathUtil.interpolate(prevPos, pos));
        mc.options.setCameraType(CameraType.FIRST_PERSON);
    }

}
