package daunleak.base.utils.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import daunleak.base.mixin.LevelRendererAccessor;
import net.minecraft.client.Minecraft;

public final class RenderTargets {
    private RenderTargets() {
    }

    public static RenderTarget main(Minecraft minecraft) {
        if (minecraft == null || minecraft.gameRenderer == null) return null;
        return minecraft.gameRenderer.mainRenderTarget();
    }

    public static RenderTarget entityOutline(Minecraft minecraft) {
        if (minecraft == null || minecraft.levelRenderer == null) return null;
        return ((LevelRendererAccessor) minecraft.levelRenderer).daunleak$getEntityOutlineTarget();
    }

    public static void invalidateChunks(Minecraft minecraft) {
        if (minecraft == null || minecraft.level == null || minecraft.levelRenderer == null || minecraft.gameRenderer == null) {
            return;
        }
        if (minecraft.gameRenderer.mainCamera() != null) {
            minecraft.levelRenderer.invalidateCompiledGeometry(
                    minecraft.level,
                    minecraft.options,
                    minecraft.gameRenderer.mainCamera(),
                    minecraft.getBlockColors()
            );
        }
    }

}
