"""GLSL 330 core shader sources."""

MAIN_VS = """
#version 330
uniform mat4 u_viewproj;
in vec3 in_pos;
in vec2 in_uv;
in vec3 in_normal;
in float in_ao;
out vec3 v_pos;
out vec2 v_uv;
out vec3 v_normal;
out float v_ao;
void main() {
    v_pos = in_pos;
    v_uv = in_uv;
    v_normal = in_normal;
    v_ao = in_ao;
    gl_Position = u_viewproj * vec4(in_pos, 1.0);
}
"""

MAIN_FS = """
#version 330
in vec3 v_pos;
in vec2 v_uv;
in vec3 v_normal;
in float v_ao;
out vec4 f_color;

uniform sampler2D u_tex;
uniform sampler2D u_shadow;
uniform mat4 u_light_vp;
uniform vec3 u_sun;
uniform vec3 u_cam;
uniform vec3 u_tint;
uniform vec3 u_fog_color;
uniform vec2 u_fog;
uniform vec2 u_shadow_texel;
uniform float u_shadow_bias;
uniform float u_shadow_normal_offset;
uniform float u_shadow_strength;
uniform float u_exposure;
uniform float u_ambient;
uniform float u_sun_intensity;
uniform float u_alpha_cut;
uniform int u_shadow_enabled;
uniform int u_blend;

float shadow_factor(vec3 world, vec3 n) {
    vec4 lp = u_light_vp * vec4(world + n * u_shadow_normal_offset, 1.0);
    vec3 p = lp.xyz / lp.w * 0.5 + 0.5;
    if (p.x <= 0.001 || p.x >= 0.999 || p.y <= 0.001 || p.y >= 0.999 || p.z > 1.0) {
        return 1.0;
    }
    float sum = 0.0;
    for (int i = -1; i <= 1; i++) {
        for (int j = -1; j <= 1; j++) {
            float d = texture(u_shadow, p.xy + vec2(float(i), float(j)) * u_shadow_texel * 1.1).r;
            sum += (p.z - u_shadow_bias <= d) ? 1.0 : 0.0;
        }
    }
    return sum / 9.0;
}

void main() {
    vec4 texel = texture(u_tex, v_uv);
    if (texel.a < u_alpha_cut) discard;

    vec3 albedo = pow(max(texel.rgb * u_tint, vec3(0.0)), vec3(2.2));
    vec3 N = normalize(v_normal);
    vec3 L = normalize(u_sun);
    float ndl = max(dot(N, L), 0.0);
    float sh = (u_shadow_enabled != 0) ? mix(1.0, shadow_factor(v_pos, N), u_shadow_strength) : 1.0;

    float ao = clamp(v_ao, 0.0, 1.0);
    float hemi = N.y * 0.5 + 0.5;
    vec3 sky_amb = vec3(0.56, 0.68, 0.92);
    vec3 ground_amb = vec3(0.46, 0.39, 0.31);
    vec3 ambient = mix(ground_amb, sky_amb, hemi) * u_ambient;
    vec3 sun_col = vec3(1.0, 0.90, 0.74) * u_sun_intensity;

    // Soft wrap of the sun term on a tiny scale keeps grazing roof faces readable.
    float ao_sun = mix(0.60, 1.0, ao);
    vec3 direct = sun_col * ndl * sh * ao_sun;
    vec3 lit = albedo * (ambient * ao + direct);

    float dist = length(v_pos - u_cam);
    float fog_f = 0.0;
    if (u_fog.y > u_fog.x) {
        fog_f = clamp((dist - u_fog.x) / (u_fog.y - u_fog.x), 0.0, 1.0);
        fog_f = fog_f * fog_f * (3.0 - 2.0 * fog_f);
    }
    vec3 fog_lin = pow(u_fog_color, vec3(2.2));
    vec3 col = mix(lit, fog_lin, fog_f);

    col *= u_exposure;
    // ACES-ish filmic curve (Narkowicz)
    vec3 c = col;
    c = (c * (2.51 * c + 0.03)) / (c * (2.43 * c + 0.59) + 0.14);
    c = pow(clamp(c, 0.0, 1.0), vec3(1.0 / 2.2));
    float out_a = (u_blend != 0) ? clamp(texel.a, 0.0, 1.0) : 1.0;
    f_color = vec4(c, out_a);
}
"""

SHADOW_VS = """
#version 330
uniform mat4 u_light_vp;
in vec3 in_pos;
in vec2 in_uv;
out vec2 v_uv;
void main() {
    v_uv = in_uv;
    gl_Position = u_light_vp * vec4(in_pos, 1.0);
}
"""

SHADOW_FS = """
#version 330
in vec2 v_uv;
uniform sampler2D u_tex;
void main() {
    if (texture(u_tex, v_uv).a < 0.5) discard;
}
"""

SKY_VS = """
#version 330
out vec2 v_uv;
void main() {
    vec2 p = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));
    v_uv = p;
    gl_Position = vec4(p * 2.0 - 1.0, 1.0, 1.0);
}
"""

SKY_FS = """
#version 330
in vec2 v_uv;
out vec4 f_color;
uniform vec3 u_horizon;
uniform vec3 u_zenith;
void main() {
    float h = clamp(v_uv.y, 0.0, 1.0);
    float t = smoothstep(0.0, 0.60, h);
    vec3 col = mix(u_horizon, u_zenith, t);
    vec2 d = v_uv - vec2(0.5, 0.46);
    col += vec3(0.07, 0.05, 0.01) * exp(-dot(d, d) * 7.0);
    f_color = vec4(col, 1.0);
}
"""
