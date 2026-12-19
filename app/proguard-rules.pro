# STRIDE release (R8) rules.
# Room, Hilt/Dagger, DataStore, Compose and kotlinx.serialization ship their own consumer rules;
# only project-specific rules belong here.

# Type-safe Navigation routes are resolved by their serializers at runtime.
-keep @kotlinx.serialization.Serializable class com.stride.fitness.**.navigation.** { *; }

# Keep readable stack traces for crash reports the user may choose to share.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
