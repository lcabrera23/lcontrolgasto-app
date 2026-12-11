# SQLCipher usa JNI: conservar sus clases nativas
-keep class net.zetetic.database.** { *; }
-keep class net.zetetic.database.sqlcipher.** { *; }

# kotlinx.serialization (respaldo y version.json)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers @kotlinx.serialization.Serializable class com.lcontrol.finanzas.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
