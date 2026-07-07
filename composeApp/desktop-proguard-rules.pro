# ProGuard rules for the DESKTOP release distributable (Android uses proguard-rules.pro).

# Haze's Skiko backend references ShaderBrush.createShader by a mangled inline name
# that varies across Compose versions; it resolves at runtime but not statically.
-dontwarn dev.chrisbanes.haze.**
