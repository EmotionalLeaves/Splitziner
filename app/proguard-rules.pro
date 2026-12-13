# Keep Lumen's own code as written (the device test reaches into it, and it uses a little reflection).
-keep class io.github.emotionalleaves.lumen.** { *; }
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-dontwarn org.json.**
# The on-device test runner relies on the app's copy of androidx.tracing; without this the
# instrumentation crashes before any test runs.
-keep class androidx.tracing.** { *; }
