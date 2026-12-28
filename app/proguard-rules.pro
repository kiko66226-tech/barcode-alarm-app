# Add project specific ProGuard rules here.
# ML Kit and CameraX include their own consumer proguard rules; the rules below
# provide explicit protection for reflection, JNI, and Android component lookups.

# Keep core alarm entry points & manifest-registered components
-keep public class com.example.barcodealarm.MainActivity { *; }
-keep public class com.example.barcodealarm.ui.AlarmActivity { *; }
-keep public class com.example.barcodealarm.alarm.AlarmService { *; }
-keep public class com.example.barcodealarm.alarm.AlarmReceiver { *; }

# Keep Google ML Kit barcode scanning & native Barhopper bindings
-keep class com.google.mlkit.vision.barcode.** { *; }
-keep class com.google.mlkit.vision.common.** { *; }
-keep class com.google.mlkit.common.** { *; }
-keep class com.google.android.libraries.barhopper.** { *; }
-keep class com.google.photos.vision.barhopper.** { *; }
-dontwarn com.google.mlkit.**

# Keep CameraX core/camera2 reflective config providers
-keep class androidx.camera.camera2.Camera2Config$DefaultProvider { *; }
-keep class androidx.camera.core.impl.** { *; }
-keep class * implements androidx.camera.core.CameraXConfig$Provider { *; }

# Keep native JNI method names intact
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# Defense in depth: strip verbose, debug, and info Android Log calls in release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
