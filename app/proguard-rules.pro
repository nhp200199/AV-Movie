# Keep source file and line number info for deobfuscating Play Console crash traces via mapping.txt
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep Gson DTO models and their fields/constructors in data.model
-keep class com.av.movie.data.model.** { *; }

# Keep Navigation Compose type-safe routes, enums, and kotlinx.serialization serializers
-keep enum com.av.movie.domain.model.Category { *; }
-keepnames class com.av.movie.presentation.navigation.**
-if @kotlinx.serialization.Serializable class **
-keep class <1> { *; }
-if @kotlinx.serialization.Serializable class **
-keep class <1>$** { *; }

# Keep Retrofit service interfaces and generic signatures for Call, Response, and Coroutines
-keep interface com.av.movie.data.api.** { *; }
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation