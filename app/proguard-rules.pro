-keep class com.ardyproject.armediaplayer.** { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase {
    <init>();
}
