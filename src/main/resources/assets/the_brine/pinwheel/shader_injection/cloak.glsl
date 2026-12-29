uniform float TheBrineCloak;

/* From the Aero Cloaking Core (MIT), see licenses/aerocloakingcore.txt. Every pixel is either drawn as usual or not at all. */
float theBrineGrain(vec2 pixel) {
    return fract(52.9829189 * fract(dot(pixel, vec2(0.06711056, 0.00583715))));
}

void head() {
    if (TheBrineCloak > 0.0 && theBrineGrain(floor(gl_FragCoord.xy)) < clamp(TheBrineCloak, 0.0, 1.0)) {
        discard;
    }
}
