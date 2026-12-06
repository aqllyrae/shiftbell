# 保留 Shizuku 相关类：通过反射访问其私有方法，混淆会破坏方法名匹配
-keep class rikka.shizuku.** { *; }
-keep class moe.shizuku.** { *; }
-dontwarn rikka.shizuku.**

# 反射调用的方法名不可被改写
-keepclassmembers class rikka.shizuku.Shizuku {
    private static java.lang.Process newProcess(java.lang.String[], java.lang.String[], java.lang.String);
}
