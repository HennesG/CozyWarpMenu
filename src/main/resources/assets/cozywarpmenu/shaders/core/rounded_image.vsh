#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    mat4 TextureMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
};
layout(std140) uniform Projection {
    mat4 ProjMat;
};

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;

layout(location = 0) out vec2 localPos;
layout(location = 1) out vec4 vertexColor;
layout(location = 2) flat out vec2 halfExtent;
layout(location = 3) flat out float radius;
layout(location = 4) flat out vec2 cropFrac;

void main() {
    // Entpacken: [axis:1 bei Bit 20][crop:12 ab Bit 8][radius:8, halbe Einheiten]
    int bits = int(Position.z + 0.5);
    int rad  = bits & 255;
    int crop = (bits >> 8) & 4095;
    int axis = (bits >> 20) & 1;
    float f = float(crop) / 4095.0;

    gl_Position = ProjMat * ModelViewMat * vec4(Position.xy, 0.0, 1.0);

    localPos = UV0;
    vertexColor = Color;
    halfExtent = abs(UV0) - vec2(1.0);        // 1 Einheit Rand für das Anti-Aliasing
    radius = float(rad) * 0.5;
    cropFrac = (axis == 0) ? vec2(f, 1.0) : vec2(1.0, f);
}