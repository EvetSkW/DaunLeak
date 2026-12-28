package daunleak.base.utils.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4f;

public final class RenderProjections {
    private RenderProjections() {
    }

    public static Matrix4f level(Minecraft minecraft) {
        CameraRenderState state = cameraState(minecraft);
        if (state != null && state.projectionMatrix != null) {
            return new Matrix4f(state.projectionMatrix);
        }
        return withFov(minecraft, minecraft.options.fov().get());
    }

    public static Matrix4f withFov(Minecraft minecraft, float fov) {
        CameraRenderState state = cameraState(minecraft);
        float far = state != null
                ? state.depthFar
                : Math.max(minecraft.options.renderDistance().get() * 16.0F, minecraft.options.cloudRange().get() * 16.0F);
        float aspect = (float) minecraft.getWindow().getWidth() / minecraft.getWindow().getHeight();
        return new Matrix4f().perspective(fov * (float) Math.PI / 180.0F, aspect, 0.05F, far);
    }

    private static CameraRenderState cameraState(Minecraft minecraft) {
        if (minecraft == null || minecraft.gameRenderer == null || minecraft.gameRenderer.gameRenderState() == null) {
            return null;
        }
        if (minecraft.gameRenderer.gameRenderState().levelRenderState == null) {
            return null;
        }
        return minecraft.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
    }
}
