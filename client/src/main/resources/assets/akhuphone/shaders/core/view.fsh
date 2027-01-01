#version 330
#extension GL_ARB_separate_shader_objects : require

// As core/position_tex_color, but without its discard: the game leaves far fog with an alpha of zero.
uniform sampler2D Sampler0;

layout(location = 0) in vec2 texCoord0;
layout(location = 1) in vec4 vertexColor;

layout(location = 0) out vec4 fragColor;

void main() {
    fragColor = vec4(texture(Sampler0, texCoord0).rgb * vertexColor.rgb, 1.0);
}
