#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    mat4 TextureMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
};

uniform sampler2D Sampler0;

layout(location = 0) in vec2 localPos;
layout(location = 1) in vec4 vertexColor;
layout(location = 2) flat in vec2 halfExtent;
layout(location = 3) flat in float radius;
layout(location = 4) flat in vec2 cropFrac;

layout(location = 0) out vec4 fragColor;

float sdRoundBox(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

void main() {
    float d = sdRoundBox(localPos, halfExtent, radius);
    float aa = max(fwidth(d), 0.0001);
    float cover = clamp(0.5 - d / aa, 0.0, 1.0);
    if (cover <= 0.0) {
        discard;
    }

    // Position im sichtbaren Rechteck 0..1, dann auf den gewählten Bildausschnitt abbilden
    vec2 t = clamp(localPos / (2.0 * halfExtent) + 0.5, 0.0, 1.0);
    vec2 uv = 0.5 + (t - 0.5) * cropFrac;

    // Die Textur ist vormultipliziert (kein dunkler Saum an transparenten Rändern)
    vec4 tex = texture(Sampler0, uv);
    float a = vertexColor.a;
    fragColor = vec4(tex.rgb * vertexColor.rgb * a, tex.a * a) * cover * ColorModulator;
}