#version 150
// A rectangle of the window with no vertex data: (left, top, width, height) in pixels from the top left.

uniform vec2 window;
uniform vec4 place;

out vec2 uv;

void main() {
    uv = vec2(gl_VertexID & 1, gl_VertexID >> 1);
    vec2 at = (place.xy + uv * place.zw) / window;
    gl_Position = vec4(at.x * 2.0 - 1.0, 1.0 - at.y * 2.0, 0.0, 1.0);
}
