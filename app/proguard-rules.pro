# ProGuard rules for RecallingMemories

# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Hilt
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }
-keep class * extends dagger.hilt.android.lifecycle.HiltViewModel

# 高德地图 SDK
-keep class com.amap.api.** { *; }
-keep class com.autonavi.** { *; }
-keep class com.a.a.** { *; }
-keep class com.loc.** { *; }
-dontwarn com.amap.api.**
-dontwarn com.autonavi.**
-dontwarn com.a.a.**
-dontwarn com.loc.**

# Gson 序列化的草稿/数据类需保留字段名
-keep class com.recallingmemories.service.DraftService$DraftState { *; }
-keepclassmembers class com.recallingmemories.data.model.** { <fields>; }
-keepclassmembers class com.recallingmemories.domain.model.** { <fields>; }

# Gson 泛型反序列化（WidgetSnapshotStore 用 TypeToken<List<Memory>>）：
# 需保留 TypeToken 子类与 domain.model 类名，并保留泛型签名，否则 release 混淆后
# 会被反序列化成 LinkedTreeMap，widget 那年今日快照显示为空。
-keep class * extends com.google.gson.reflect.TypeToken
-keep class com.recallingmemories.domain.model.** { *; }
-keepattributes Signature

# Compose
-dontwarn androidx.compose.**

# SLF4J binding is optional for libraries such as iText; Android app does not ship a StaticLoggerBinder.
-dontwarn org.slf4j.impl.StaticLoggerBinder

# Kotlin Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}

# Keep data classes
-keepclassmembers class com.recallingmemories.data.model.** { *; }
-keepclassmembers class com.recallingmemories.domain.model.** { *; }
