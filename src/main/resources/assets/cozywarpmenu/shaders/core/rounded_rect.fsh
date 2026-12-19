#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    mat4 TextureMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
};

layout(location = 0) in vec2 localPos;
layout(location = 1) in vec4 vertexColor;
layout(location = 2) flat in vec2 halfExtent;
layout(location = 3) flat in float radius;
layout(location = 4) flat in float expandPx;
layout(location = 5) flat in float thickness;
layout(location = 6) flat in int modeId;

layout(location = 0) out vec4 fragColor;

float sdRoundBox(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

vec3 hsv2rgb(vec3 c) {
    vec4 K = vec4(1.0, 2.0 / 3.0, 1.0 / 3.0, 3.0);
    vec3 p = abs(fract(c.xxx + K.xyz) * 6.0 - K.www);
    return c.z * mix(K.xxx, clamp(p - K.xxx, 0.0, 1.0), c.y);
}

void main() {
    float d = sdRoundBox(localPos, halfExtent, radius);
    float aa = max(fwidth(d), 0.0001);
    float cover = clamp(0.5 - d / aa, 0.0, 1.0);

    vec3 rgb = vertexColor.rgb;
    float alpha;

    if (modeId == 1) {                                 // Schatten
        float t = 1.0 - clamp(d / expandPx, 0.0, 1.0);
        alpha = t * t;
    } else if (modeId == 2) {                          // Rahmen
        float inner = clamp(0.5 - (d + thickness) / aa, 0.0, 1.0);
        alpha = cover - inner;
    } else if (modeId == 3) {                          // Glow
        float t = 1.0 - clamp(d / expandPx, 0.0, 1.0);
        alpha = t * t * t * (1.0 - cover);
    } else {
        // 0 = Füllung, 4 = Farbton-Leiste, 5 = Schachbrett, 6 = Sättigung/Helligkeit
        alpha = cover;
        vec2 t = clamp(localPos / (2.0 * halfExtent) + 0.5, 0.0, 1.0);   // Position im Rechteck, 0..1
        if (modeId == 4) {
            float hue = (halfExtent.y > halfExtent.x) ? t.y : t.x;   // senkrechte Leiste: Farbton von oben nach unten
            rgb = hsv2rgb(vec3(hue, 1.0, 1.0));
        } else if (modeId == 5) {
            vec2 cell = floor((localPos + halfExtent) / 3.0);
            rgb = mix(vec3(0.82), vec3(0.58), mod(cell.x + cell.y, 2.0));
        } else if (modeId == 6) {
            // vertexColor = reiner Farbton: links weiß, rechts Farbton, nach unten schwarz
            rgb = mix(vec3(1.0), vertexColor.rgb, t.x) * (1.0 - t.y);
        }
    }

    vec4 color = vec4(rgb, vertexColor.a * alpha);
    if (color.a == 0.0) {
        discard;
    }
    fragColor = color * ColorModulator;
}