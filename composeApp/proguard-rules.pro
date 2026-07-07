# R8 rules for the Bulbous release build.
# Philosophy: targeted keeps only at the actual reflection boundaries. Broad
# "-keep class **" rules would neuter shrinking (the point of enabling R8).

# ------------------------------------------------------------------
# kotlinx.serialization
# The library ships consumer rules, but polymorphic/companion lookup paths
# used by Json.decodeFromString need the companions and serializer() methods
# of our own serializable classes preserved.
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.**

-keepclassmembers class com.rtapps.bulbous.** {
    *** Companion;
}
-keepclasseswithmembers class com.rtapps.bulbous.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# ------------------------------------------------------------------
# Glance app widget
# Action callbacks (ToggleBulbAction, RefreshAction) are instantiated
# reflectively by androidx.glance from class references in action parameters.
-keep class * implements androidx.glance.appwidget.action.ActionCallback

# Manifest-declared components (BulbousWidgetReceiver, services, activities)
# are kept automatically via AAPT rules — no manual keeps needed.

# ------------------------------------------------------------------
# Koin
# No rules on purpose: definitions are DSL lambdas with direct constructor
# references; Koin performs no reflection on user classes here. If a
# release-only resolution failure ever appears, add a targeted keep for the
# affected class instead of a blanket org.koin.** rule.

# ------------------------------------------------------------------
# Logging
# Remove verbose/debug Log calls (and their argument evaluation) from release
# bytecode entirely. Complements the runtime LogConfig gate: this kills the
# call sites; the gate covers debug builds and the JVM target.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
