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
layout(location = 4) flat out float expandPx;
layout(location = 5) flat out float thickness;
layout(location = 6) flat out int modeId;

void main() {
    // Entpacken: [mode:3][expand:7][thickness:6][radius:8]
    int bits = int(Position.z + 0.5);
    int rad    = bits & 255;
    int thick  = (bits >> 8) & 63;
    int expand = (bits >> 14) & 127;
    int mode   = (bits >> 21) & 7;

    gl_Position = ProjMat * ModelViewMat * vec4(Position.xy, 0.0, 1.0);

    localPos = UV0;
    vertexColor = Color;
    halfExtent = abs(UV0) - vec2(float(expand));
    radius = float(rad) * 0.5;
    expandPx = float(expand);
    thickness = float(thick) * 0.25;
    modeId = mode;
}