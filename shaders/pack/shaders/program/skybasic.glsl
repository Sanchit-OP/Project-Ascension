// The game's own sky pieces: the blue disc, the dusk fan, the plane under the world. The sky pass has already painted all of
// that, so only the stars are let through.
#include "/lib/world.glsl"
uniform int renderStage;
#ifdef VERTEX
out vec4 tint;
void main() {
    gl_Position = ftransform();
    tint = gl_Color;
}
#endif
#ifdef FRAGMENT
in vec4 tint;
/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 result;
void main() {
    if (renderStage != MC_RENDER_STAGE_STARS) {
        discard;
    }
    result = vec4(pow(tint.rgb, vec3(2.2)), tint.a);
}
#endif
