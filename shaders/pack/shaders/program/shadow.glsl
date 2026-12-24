#include "/lib/world.glsl"
#include "/lib/shadow.glsl"
#ifdef VERTEX
out vec2 uv;
out vec4 tint;
void main() {
    gl_Position = ftransform();
    gl_Position.xyz = bendShadow(gl_Position.xyz);
    uv = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    tint = gl_Color;
}
#endif
#ifdef FRAGMENT
uniform sampler2D gtexture;
in vec2 uv;
in vec4 tint;
layout(location = 0) out vec4 result;
void main() {
    result = texture(gtexture, uv) * tint;
    if (result.a < 0.1) {
        discard;
    }
}
#endif
