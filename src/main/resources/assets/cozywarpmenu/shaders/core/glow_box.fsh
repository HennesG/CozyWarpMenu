#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    mat4 TextureMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
};

layout(location = 0) in vec2 texCoord0;
layout(location = 1) in vec4 vertexColor;

layout(location = 0) out vec4 fragColor;

void main() {
    // Marker: u > 1.5 heißt "Vollfarbe ohne Effekt" (benutzen wir für die Kanten)
    if (texCoord0.x > 1.5) {
        fragColor = vertexColor * ColorModulator;
        return;
    }

    // Abstand zum nächsten Seitenrand: 0 am Rand, 0.5 in der Mitte
    float d = min(min(texCoord0.x, 1.0 - texCoord0.x),
                  min(texCoord0.y, 1.0 - texCoord0.y));

    // rim: 1 direkt am Rand, fällt bis d = 0.35 weich auf 0 ab
    float rim = 1.0 - smoothstep(0.0, 0.35, d);

    vec4 c = vertexColor;
    c.rgb = mix(c.rgb, vec3(1.0), rim * 0.35); // Rand leicht aufgehellt
    c.a  *= mix(0.25, 1.0, rim);               // Mitte durchsichtig, Rand kräftig

    if (c.a == 0.0) {
        discard;
    }
    fragColor = c * ColorModulator;
}