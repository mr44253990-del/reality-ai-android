# Reality AI ProGuard rules.
# Keep Room entities/DAOs, Hilt entry points and DataStore serializers.
-keep class com.rakibul.realityai.data.local.** { *; }
-keep class com.rakibul.realityai.domain.model.** { *; }
-keep class * extends androidx.room.RoomDatabase
-keep @dagger.hilt.android.HiltAndroidApp class * { *; }
-keep @dagger.hilt.android.AndroidEntryPoint class * { *; }
-dontwarn androidx.security.crypto.**
