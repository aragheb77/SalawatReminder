# kotlinx.serialization ships consumer rules. Keep our serializable models explicitly for safety.
-keep,includedescriptorclasses class app.salahreminder.**$$serializer { *; }
-keepclassmembers class app.salahreminder.** { *** Companion; }
-keepclasseswithmembers class app.salahreminder.** { kotlinx.serialization.KSerializer serializer(...); }
