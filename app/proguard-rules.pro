# Preserve Go / gomobile bindings for AndroidLibXrayLite
-keep class libv2ray.** { *; }
-keep interface libv2ray.** { *; }
-keep class go.** { *; }
-keep interface go.** { *; }
-dontwarn go.**
-dontwarn libv2ray.**
