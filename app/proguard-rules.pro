# Neva 实验构建的 R8 / ProGuard 规则

# 保留注解与内部类（kotlinx.serialization 依赖注解元数据）
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

# kotlinx-serialization-json 的 Companion / serializer 需保留，
# 否则会出现 NoClassDefFoundError: kotlinx.serialization.json.JsonObjectSerializer
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# 保护本项目 @Serializable 数据类生成的 $serializer 与 Companion，
# 让 R8 既能裁剪未调用的业务方法，又不破坏 JSON 解析。
-keep,includedescriptorclasses class com.nevkythera.neva.api.**$$serializer { *; }
-keepclassmembers class com.nevkythera.neva.api.** {
    *** Companion;
}
-keepclasseswithmembers class com.nevkythera.neva.api.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Compose / Wear 运行时通过反射或元数据使用的类
-dontwarn androidx.wear.**
-dontwarn kotlinx.serialization.**

# 方屏虫条的过冲压缩：反射调用 material3 internal 类 OffsetOverscrollEffect 的
# getOverscrollFraction()。R8 会重命名/裁剪 internal 成员，必须 keep 该 public 方法名，
# 否则反射 NoSuchMethodException → 过冲压缩静默失效。
-keep class androidx.wear.compose.material3.OffsetOverscrollEffect {
    public float getOverscrollFraction();
}

# 系统返回动画：复用官方 dismiss 分支，反射调用 SwipeToDismissBoxState 的
# getSwipeableState$compose_foundation()（Kotlin internal / JVM public）取出
# SwipeableV2State，再 animateTo(Dismissed)。R8 会重命名 internal 方法，必须 keep 方法名。
-keep class androidx.wear.compose.foundation.SwipeToDismissBoxState {
    public androidx.wear.compose.foundation.SwipeableV2State getSwipeableState$compose_foundation();
}
# animateTo 是 suspend 方法，JVM 签名 animateTo(Object targetValue, float velocity, Continuation)
# 返回值为 Object（suspend 桥接），不要用 void 限定导致 keep 不匹配；用 *** 通配返回类型。
-keep class androidx.wear.compose.foundation.SwipeableV2State {
    *** animateTo(...);
}
