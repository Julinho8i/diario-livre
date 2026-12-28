# Room
-keep class * extends androidx.room.RoomDatabase { <init>(...); }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao class * { *; }
# WorkManager workers are instantiated reflectively
-keep class org.opendiario.app.reminder.ReminderWorker { <init>(...); }
-keep class org.opendiario.app.media.CompressImageWorker { <init>(...); }
