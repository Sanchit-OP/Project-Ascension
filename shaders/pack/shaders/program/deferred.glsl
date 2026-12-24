// Before anything clear is drawn, the picture is kept, so that water can bend and mirror it.
#ifdef VERTEX
#include "/program/screen.glsl"
#endif
#ifdef FRAGMENT
uniform sampler2D colortex0;
in vec2 at;
/* RENDERTARGETS: 5 */
layout(location = 0) out vec4 result;
void main() {
    result = vec4(texture(colortex0, at).rgb, 1.0);
}
#endif
