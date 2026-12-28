#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};
layout(std140) uniform Projection {
    mat4 ProjMat;
};

layout(location = 0) in vec3 Position;

layout(location = 0) out vec3 skyDir;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    // TextureMat несёт поворот грани БЕЗ камеры -> мировое направление неба (фиксировано при взгляде по сторонам)
    skyDir = (TextureMat * vec4(Position, 1.0)).xyz;
}
