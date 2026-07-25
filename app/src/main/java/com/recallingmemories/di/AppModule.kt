package com.recallingmemories.di

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    // 定位能力现由 LocationService 内部直接使用高德 AMapLocationClient（见 service/LocationService.kt），
    // 不再依赖 Google Play Services 的 FusedLocationProviderClient，故此处无需提供。
    // @ApplicationContext Context 由 Hilt 默认绑定，无需手动 provide。
    // 保留模块以供后续其他 Application 级依赖使用。
}
