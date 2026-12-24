// Vanilla's textured sky: its sun and moon are switched off (shaders.properties) and the End's grey noise is not wanted, so
// only a sky another mod or this one draws for itself comes through, as its own light.
uniform int renderStage;
#ifdef VERTEX
out vec4 tint;
out vec2 uv;
void main() {
    gl_Position = ftransform();
    tint = gl_Color;
    uv = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
}
#endif
#ifdef FRAGMENT
uniform sampler2D gtexture;
in vec4 tint;
in vec2 uv;
/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 result;
void main() {
#if defined WORLD_END || defined WORLD_MOON
    discard;
#endif
    vec4 colour = texture(gtexture, uv) * tint;
    result = vec4(pow(colour.rgb, vec3(2.2)), colour.a);
}
#endif
