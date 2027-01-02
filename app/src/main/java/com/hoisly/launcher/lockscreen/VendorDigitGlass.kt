package com.hoisly.launcher.lockscreen

/*
 * Shader dari Liquid Glass Lock (com.vietbm). BUKAN kode Hoisly.
 * Menurut developer Hoisly, pembuatnya mengizinkan lewat Instagram: khusus developer,
 * tidak disebarkan ke orang lain. Jangan push ke repo publik atau rilis APK yang memuat file ini.
 */
internal const val VENDOR_DIGIT_AGSL = """
uniform shader plate;
uniform shader heightMap;
uniform shader glyphMask;
uniform float4 plateMap;   // xy: plate px at local (0,0); zw: plate px per local px
uniform float2 offset;     // add to coord to get TimeView-local pixels
uniform float refraction;
uniform float slopeStep;
uniform float chroma;
uniform float vibrancy;
layout(color) uniform half4 surface;
uniform float3 sheen;      // top y, fade length, alpha

const float3 LIGHT = float3(-0.4467, -0.7444, 0.4963);
const float3 HALF_VEC = float3(-0.2582, -0.4303, 0.8650);
const float SHADE = 0.06;
const float SPECULAR = 0.45;
const float SHININESS = 16.0;
const float FRESNEL = 0.40;

half4 content(float2 local) {
    half4 c = plate.eval(plateMap.xy + local * plateMap.zw);
    half luma = dot(c.rgb, half3(0.213, 0.715, 0.072));
    c.rgb = clamp(mix(half3(luma), c.rgb, half(vibrancy)), half3(0.0), half3(c.a));
    return c;
}

float heightAt(float2 p) {
    return heightMap.eval(p).a;
}

half4 light(half4 color, float3 n, float edge) {
    float3 rgb = float3(color.rgb);
    float facing = dot(n, LIGHT) - LIGHT.z;
    rgb *= 1.0 + SHADE * facing;
    float spec = pow(max(dot(n, HALF_VEC), 0.0), SHININESS) * SPECULAR;
    float fres = edge * edge * edge * FRESNEL;
    rgb += (spec + fres) * float(color.a);
    return half4(half3(clamp(rgb, 0.0, 1.0)), color.a);
}

half4 glass(float2 coord) {
    float2 p = coord + offset;
    float c = heightAt(p);
    if (c < 0.01) {
        return content(coord);
    }
    float edge = clamp(2.0 * (1.0 - c), 0.0, 1.0);
    if (edge <= 0.0) {
        half4 face = content(coord);
        float gloss = pow(HALF_VEC.z, SHININESS) * SPECULAR;
        return half4(half3(clamp(float3(face.rgb) + gloss * float(face.a), 0.0, 1.0)), face.a);
    }
    float2 slope = float2(
        heightAt(p + float2(slopeStep, 0.0)) - heightAt(p - float2(slopeStep, 0.0)),
        heightAt(p + float2(0.0, slopeStep)) - heightAt(p - float2(0.0, slopeStep)));
    float len = length(slope);
    if (len < 0.0005) {
        return light(content(coord), float3(0.0, 0.0, 1.0), edge);
    }
    float2 inward = slope / len;
    float rise = sqrt(max(0.0, 1.0 - edge * edge));
    float3 normal = normalize(float3(-inward * edge, rise));
    float bend = (1.0 - rise) * refraction;
    float2 base = coord + inward * bend;
    half4 mid = content(base);
    if (chroma > 0.0) {
        float2 split = inward * bend * chroma;
        mid.r = content(base + split).r;
        mid.b = content(base - split).b;
    }
    return light(mid, normal, edge);
}

half4 main(float2 coord) {
    half cover = glyphMask.eval(coord).a;
    if (cover <= 0.0) {
        return half4(0.0);
    }
    half4 c = refraction > 0.0 ? glass(coord) : content(coord);
    half4 s = half4(surface.rgb * surface.a, surface.a);
    c = s + c * (1.0 - s.a);
    float t = clamp((coord.y - sheen.x) / max(sheen.y, 1.0), 0.0, 1.0);
    half a = half(sheen.z * (1.0 - t));
    c = half4(1.0) * a + c * (1.0 - a);
    return c * cover;
}

"""
