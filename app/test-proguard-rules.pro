-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.checkerframework.**
-dontobfuscate
# Keep the tests themselves: without these, R8 drops the @Test annotations and the
# emulator run finds zero tests and still "passes".
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep @org.junit.runner.RunWith class * { *; }
-keepclassmembers class * { @org.junit.Test <methods>; @org.junit.Before <methods>; @org.junit.After <methods>; @org.junit.Rule *; }
-keep class androidx.test.** { *; }
-keep class org.junit.** { *; }
-dontwarn androidx.test.**
-dontwarn org.junit.**
