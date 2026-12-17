# Peanuts Engine R8 / ProGuard keep rules
# Aggressively strips unused material-icons-extended, Compose, Material3, and Kotlin code
# while preserving all JNI entry points, native callbacks, and reflection targets.

-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod

# 1. Keep all native methods and their enclosing classes
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# 2. Keep JNI bridge, importer, overlay, and generated game profile classes
-keep class dev.peanuts.** { *; }

# 3. Keep top-level engine/activity/bridge classes (single '*' excludes .ui.** so Compose UI shrinks)
-keep class dev.nxnative.android.* { *; }

# 4. Keep UI config data models (JSON parsed)
-keep class dev.nxnative.android.ui.config.** { *; }

# 5. Keep Android components declared in AndroidManifest.xml
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Application
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.content.ContentProvider

# 6. Keep JNI callbacks looked up via GetMethodID on runtime object classes (including synthetic lambdas)
-keepclassmembers class * implements dev.peanuts.importer.Native$Progress {
    public void on(java.lang.String, long, long);
}
-keepclassmembers class * {
    void onRumble(int, float, float);
}
