package com.archos.mediacenter.video.player;

import android.content.Context;
import android.opengl.GLES20;

/**
 * Flat 2D video drawn through a fragment shader: brightness, contrast, saturation, exposure, gamma and an
 * optional HDR (PQ / BT.2020) to SDR (BT.709) conversion. It reuses the 2D path of the stereo effect, only the
 * shader of the video differs. The values come from {@link VideoAdjust} and are read on every frame.
 */
public class AdjustEffect extends StereoDiveEffect {

    private static final String FRAGMENT_SHADER =
            "#extension GL_OES_EGL_image_external : require\n" +
            "#ifdef GL_FRAGMENT_PRECISION_HIGH\n" +
            "precision highp float;\n" +
            "#else\n" +
            "precision mediump float;\n" +
            "#endif\n" +
            "uniform samplerExternalOES s_texture;\n" +
            "uniform vec4 u_filter;\n" +
            "uniform vec4 u_adjust;\n" +   // x brightness, y contrast, z saturation, w exposure gain
            "uniform vec2 u_extra;\n" +    // x 1 / gamma, y HDR to SDR (0 / 1)
            "varying vec2 v_texCoord;\n" +
            "vec3 pqToLinear(vec3 e) {\n" +
            "  vec3 p = pow(clamp(e, 0.0, 1.0), vec3(1.0 / 78.84375));\n" +
            "  vec3 num = max(p - vec3(0.8359375), vec3(0.0));\n" +
            "  vec3 den = vec3(18.8515625) - 18.6875 * p;\n" +
            "  return pow(num / den, vec3(1.0 / 0.1593017578125));\n" +   // 1.0 = 10000 nits
            "}\n" +
            "float mobius(float x) {\n" +   // soft shoulder, 1.0 = SDR white, peak about 800 nits
            "  float j = 0.3;\n" +
            "  float peak = 4.0;\n" +
            "  if (x <= j) return x;\n" +
            "  float a = -j * j * (peak - 1.0) / (j * j - 2.0 * j + peak);\n" +
            "  float b = (j * j - 2.0 * j * peak + peak) / (peak - 1.0);\n" +
            "  return (b * b + 2.0 * b * j + j * j) / (b - a) * (x + a) / (x + b);\n" +
            "}\n" +
            "void main() {\n" +
            "  vec4 c = texture2D(s_texture, v_texCoord);\n" +
            "  vec3 rgb = c.rgb;\n" +
            "  if (u_extra.y > 0.5) {\n" +
            "    vec3 lin = pqToLinear(rgb) * (10000.0 / 203.0);\n" +
            "    vec3 s;\n" +
            "    s.r = dot(vec3(1.6605, -0.5876, -0.0728), lin);\n" +
            "    s.g = dot(vec3(-0.1246, 1.1329, -0.0083), lin);\n" +
            "    s.b = dot(vec3(-0.0182, -0.1006, 1.1187), lin);\n" +
            "    s = max(s, vec3(0.0));\n" +
            "    float l = dot(s, vec3(0.2126, 0.7152, 0.0722));\n" +
            "    s *= mobius(l) / max(l, 0.00001);\n" +
            "    rgb = pow(clamp(s, 0.0, 1.0), vec3(1.0 / 2.2));\n" +
            "  }\n" +
            "  if (u_adjust.w != 1.0) {\n" +
            "    rgb = pow(rgb, vec3(2.2)) * u_adjust.w;\n" +
            "    rgb = pow(clamp(rgb, 0.0, 1.0), vec3(1.0 / 2.2));\n" +
            "  }\n" +
            "  rgb = (rgb - 0.5) * u_adjust.y + 0.5;\n" +
            "  rgb += u_adjust.x;\n" +
            "  float gray = dot(rgb, vec3(0.2126, 0.7152, 0.0722));\n" +
            "  rgb = mix(vec3(gray), rgb, u_adjust.z);\n" +
            "  rgb = pow(clamp(rgb, 0.0, 1.0), vec3(u_extra.x));\n" +
            "  gl_FragColor = vec4(rgb, c.a) * u_filter;\n" +
            "}\n";

    public AdjustEffect(Context context) {
        super(context);
    }

    @Override
    public int getEffectType() {
        return VideoEffect.EFFECT_ADJUST;
    }

    /** Always the plain 2D picture, whatever 3D mode was forced. */
    @Override
    public int getEffectMode() {
        return VideoEffect.NORMAL_2D_MODE;
    }

    @Override
    public int getUIMode() {
        return VideoEffect.NORMAL_2D_MODE;
    }

    @Override
    protected String getEyeFragmentShader() {
        return FRAGMENT_SHADER;
    }

    @Override
    protected void onEyeProgramInUse(int program) {
        float brightness = VideoAdjust.get(VideoAdjust.BRIGHTNESS) / 100f;
        float contrast = VideoAdjust.get(VideoAdjust.CONTRAST) / 100f;
        float saturation = VideoAdjust.get(VideoAdjust.SATURATION) / 100f;
        float gain = (float) Math.pow(2.0, VideoAdjust.get(VideoAdjust.EXPOSURE));
        float gamma = Math.max(0.1f, VideoAdjust.get(VideoAdjust.GAMMA));
        GLES20.glUniform4f(GLES20.glGetUniformLocation(program, "u_adjust"), brightness, contrast, saturation, gain);
        GLES20.glUniform2f(GLES20.glGetUniformLocation(program, "u_extra"), 1f / gamma, VideoAdjust.isHdrToSdr() ? 1f : 0f);
    }
}
