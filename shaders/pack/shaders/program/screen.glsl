// The vertex half of every pass that paints the whole picture.
out vec2 at;
void main() {
    gl_Position = ftransform();
    at = gl_MultiTexCoord0.xy;
}
