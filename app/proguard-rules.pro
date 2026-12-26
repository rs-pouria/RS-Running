# RS Running ProGuard / R8 Rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Room entities and DAOs
-keep class com.rsrunning.app.data.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }

# Keep OSMDroid classes used reflectively
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**

# Keep Widget providers & receivers
-keep class com.rsrunning.app.widget.** { *; }
-keep class com.rsrunning.app.service.** { *; }

# Compose runtime optimizations
-dontwarn androidx.compose.**
-dontwarn kotlinx.coroutines.**
