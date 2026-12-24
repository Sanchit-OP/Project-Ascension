#version 150

// A picture times a colour, and nothing thrown away: Minecraft's own drops whatever covers less than a tenth, which is
// where every soft edge ends and all that light is (SmoothBatch).

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    fragColor = texture(Sampler0, texCoord0) * vertexColor * ColorModulator;
}
