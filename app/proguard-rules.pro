# Keep Room database schema & entities
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# Keep model data classes used for JSON backup serialization
-keep class com.sortbox.sms.data.model.** { *; }
-keep class com.sortbox.sms.ai.** { *; }
