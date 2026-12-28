package daunleak.base.utils.annotation;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Matrix4f;
import org.joml.Vector4i;

public interface DrawEngine {

    void quad(Matrix4f matrix4f, BufferBuilder buffer, float x, float y, float width, float height);

    void quad(Matrix4f matrix4f, BufferBuilder buffer, float x, float y, float width, float height, int color);
    void quadTexture(PoseStack.Pose entry, BufferBuilder buffer, float x, float y, float width, float height, Vector4i color);

    void quad(Matrix4f matrix4f, float x, float y, float width, float height, int color);
}

