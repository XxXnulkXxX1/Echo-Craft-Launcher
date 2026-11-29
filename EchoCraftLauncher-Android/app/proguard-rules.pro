# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.echocraft.launcher.** {
    *** Companion;
}
-keepclasseswithmembers class com.echocraft.launcher.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**

# 反射探测可选的游戏运行后端（Pojav/Amethyst）
-keep class net.kdt.pojavlaunch.** { *; }
