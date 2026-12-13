# Keep source file and line number info for deobfuscating Play Console crash traces via mapping.txt
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep Gson DTO models and their fields/constructors in data.model
-keep class com.av.movie.data.model.** { *; }

# Keep Navigation Compose type-safe enum arguments & route names
-keep enum com.av.movie.domain.model.Category { *; }
-keepnames class com.av.movie.presentation.navigation.**

# Keep Retrofit service interfaces
-keep,allowobfuscation,allowshrinking interface com.av.movie.data.api.** { *; }