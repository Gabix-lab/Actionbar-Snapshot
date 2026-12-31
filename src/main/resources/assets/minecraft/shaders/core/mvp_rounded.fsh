#version 150

uniform vec4 ColorModulator;
uniform vec2 RectCenter;
uniform vec2 RectHalf;
uniform vec4 ShapeParams; // x = radius/cut, y = ring/icon thickness (0 = solid), z = aa width, w = mode (0 arc, 1 chamfer, 2 reset icon, 3 back arrow)

in vec4 vertexColor;
in vec2 localPos;

out vec4 fragColor;

// Isosceles arrow head in local (tangent, radial) space: base on the radial
// line, tip along the tangent. Convex half-plane distance, exact enough for
// anti-aliasing and free of corner artefacts.
float arrowHead(vec2 p, vec2 base, vec2 tangent, vec2 radial, float w, float L) {
    vec2 q = p - base;
    float du = dot(q, tangent);
    float dv = dot(q, radial);
    float slant = (w * du + L * abs(dv) - w * L) / sqrt(w * w + L * L);
    return max(-du, slant);
}

// Clockwise circular arrow: a ring open on the right side with a bold head at
// the clockwise end of the arc, pointing down-right. Geometry is normalised to
// [-1, 1] on the shorter side of the quad, so the icon stays crisp at every
// GUI scale.
float resetDistance(vec2 localPos, vec2 center, vec2 halfSize, float thickness) {
    float unit = min(halfSize.x, halfSize.y);
    vec2 uv = (localPos - center) / unit;
    float len = length(uv);
    float R = 0.46;
    float hw = max(thickness, 0.05) * 0.5;
    float ring = abs(len - R) - hw;
    // Angle clockwise from straight up (uv -y is up, +x is right).
    float ang = atan(uv.x, -uv.y);
    float g = 1.13446;      // gap centre: 65 deg clockwise from top
    float halfGap = 0.87266; // 50 deg each side: gap spans 15..115 deg
    float da = ang - g;
    da = da - floor(da / 6.2831853 + 0.5) * 6.2831853;
    float e = abs(da) - halfGap;
    // Signed distance to the gap boundary rays (positive outside the gap).
    float ray = len * sin(e);
    // Arrow head at the clockwise end of the arc, slightly overlapping it.
    float a0 = g - halfGap;
    vec2 radial = vec2(sin(a0), -cos(a0));
    vec2 tangent = vec2(cos(a0), sin(a0));
    vec2 base = radial * R - tangent * 0.08;
    float head = arrowHead(uv, base, tangent, radial, 0.26, 0.55);
    // Ring clipped to the arc outside the gap, unioned with the arrow head.
    float ringClip = max(ring, -ray);
    return min(ringClip, head);
}

// Distance to a line segment with round caps.
float segmentDistance(vec2 p, vec2 a, vec2 b, float r) {
    vec2 pa = p - a;
    vec2 ba = b - a;
    float h = clamp(dot(pa, ba) / max(dot(ba, ba), 1e-6), 0.0, 1.0);
    return length(pa - ba * h) - r;
}

// Left-pointing back arrow: a horizontal shaft with a chevron head. Geometry
// is normalised to [-1, 1] on the shorter side of the quad, so the icon stays
// crisp at every GUI scale and matches the reset glyph's stroke weight.
float backDistance(vec2 localPos, vec2 center, vec2 halfSize, float thickness) {
    float unit = min(halfSize.x, halfSize.y);
    vec2 uv = (localPos - center) / unit;
    float hw = max(thickness, 0.05) * 0.5;
    float head = min(
        segmentDistance(uv, vec2(-0.58, 0.0), vec2(-0.14, -0.44), hw),
        segmentDistance(uv, vec2(-0.58, 0.0), vec2(-0.14, 0.44), hw)
    );
    float shaft = segmentDistance(uv, vec2(-0.48, 0.0), vec2(0.62, 0.0), hw);
    return min(head, shaft);
}

void main() {
    vec2 p = abs(localPos - RectCenter);
    vec2 halfSize = max(RectHalf, vec2(0.0001));
    float aa = max(ShapeParams.z, 0.00001);
    float coverage;
    if (ShapeParams.w > 2.5) {
        float d = backDistance(localPos, RectCenter, halfSize, ShapeParams.y);
        coverage = clamp(0.5 - d / aa, 0.0, 1.0);
        if (coverage <= 0.0) discard;
        fragColor = vec4(vertexColor.rgb, vertexColor.a * coverage) * ColorModulator;
        return;
    }
    if (ShapeParams.w > 1.5) {
        float d = resetDistance(localPos, RectCenter, halfSize, ShapeParams.y);
        coverage = clamp(0.5 - d / aa, 0.0, 1.0);
        if (coverage <= 0.0) discard;
        fragColor = vec4(vertexColor.rgb, vertexColor.a * coverage) * ColorModulator;
        return;
    }
    float radius = clamp(ShapeParams.x, 0.0, min(halfSize.x, halfSize.y));
    float d;
    if (ShapeParams.w > 0.5) {
        float box = max(p.x - halfSize.x, p.y - halfSize.y);
        float diag = (p.x + p.y - (halfSize.x + halfSize.y - radius)) * 0.70710678;
        d = max(box, diag);
    } else {
        vec2 q = p - (halfSize - vec2(radius));
        d = length(max(q, vec2(0.0))) + min(max(q.x, q.y), 0.0) - radius;
    }
    if (ShapeParams.y > 0.0) {
        float outer = clamp(0.5 - d / aa, 0.0, 1.0);
        float inner = clamp(0.5 - (d + ShapeParams.y) / aa, 0.0, 1.0);
        coverage = outer * (1.0 - inner);
    } else {
        coverage = clamp(0.5 - d / aa, 0.0, 1.0);
    }
    if (coverage <= 0.0) discard;
    fragColor = vec4(vertexColor.rgb, vertexColor.a * coverage) * ColorModulator;
}
