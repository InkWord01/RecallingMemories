# ProGuard rules for RecallingMemories

# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Hilt
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }
-keep class * extends dagger.hilt.android.lifecycle.HiltViewModel

# WeChat SDK
-keep class com.tencent.mm.opensdk.** { *; }
-keep class com.recallingmemories.wxapi.** { *; }

# Compose
-dontwarn androidx.compose.**

# Kotlin Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}

# Keep data classes
-keepclassmembers class com.recallingmemories.data.model.** { *; }
-keepclassmembers class com.recallingmemories.domain.model.** { *; }
