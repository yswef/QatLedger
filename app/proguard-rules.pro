# Room
-keep class ye.qatledger.data.local.** { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase { <init>(); }

# Money/data value classes in domain are simple; keep nothing else.
-dontwarn javax.annotation.**
