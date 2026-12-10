# LinkBox 首发版本未开启混淆，规则保留供后续版本使用。
-keep class com.linkbox.data.local.entity.** { *; }
-keepclassmembers class * { @androidx.room.* <methods>; }
