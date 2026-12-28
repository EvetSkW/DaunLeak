#version 330
#extension GL_ARB_separate_shader_objects : require

// Пушинка-лоскут (Particles, режим fluff): рваный полигон-веер из ParticleEngine3D.
// UV0.x — «глубина тела»: 1 в центре лоскута, 0 на рваной кромке; затухание к краю
// и подсветку центра считает фрагментный шейдер.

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
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;

layout(location = 0) out vec4 vertexColor;
layout(location = 1) out vec2 localCoord;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vertexColor = Color * ColorModulator;
    localCoord = UV0;
}
