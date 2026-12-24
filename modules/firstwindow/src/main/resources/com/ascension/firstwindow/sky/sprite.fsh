#version 150
// One picture with premultiplied alpha.

uniform sampler2D ground;
uniform float opacity;

in vec2 uv;
out vec4 result;

void main() {
    result = texture(ground, uv) * opacity;
}
