# Persist enum names across app updates and keep saved Compose state serializable.
-keepclassmembers enum dev.pause.app.** { public static **[] values(); public static ** valueOf(java.lang.String); public static final ** *; }
-keep class dev.pause.app.Counter { *; }
-keep class dev.pause.app.Limits { *; }
-keep class dev.pause.app.Day { *; }
-keep class dev.pause.app.Badge { *; }
