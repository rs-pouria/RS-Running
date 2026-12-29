# RS Running ProGuard / R8 Rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable

# Room entities, DAOs, and generated *_Impl classes
-keep class com.rsrunning.app.data.** { *; }
-keep class com.rsrunning.app.domain.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class * extends androidx.room.RoomDatabase_Impl { *; }
-keep class androidx.room.** { *; }

# Keep MainActivity & MainViewModel constructors intact for ViewModelProvider reflection
-keep class com.rsrunning.app.MainActivity { *; }
-keep class com.rsrunning.app.MainViewModel { *; }
-keep class com.rsrunning.app.RsRunningApp { *; }

# Keep OSMDroid classes used reflectively
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**

# Keep Widget providers & receivers
-keep class com.rsrunning.app.widget.** { *; }
-keep class com.rsrunning.app.service.** { *; }

# Haze Liquid Glass backdrop blur library
-keep class dev.chrisbanes.haze.** { *; }
-dontwarn dev.chrisbanes.haze.**

# Compose runtime optimizations
-dontwarn androidx.compose.**
-dontwarn kotlinx.coroutines.**
