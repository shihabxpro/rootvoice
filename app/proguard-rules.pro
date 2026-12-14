# Vosk and sherpa-onnx reach their native code through JNI class names, so the
# wrapper classes must survive shrinking unchanged.
-keep class org.vosk.** { *; }
-keep class com.k2fsa.sherpa.onnx.** { *; }
-keep class com.sun.jna.** { *; }
-keepclasseswithmembernames class * { native <methods>; }

# kotlinx.serialization keeps generated serializers on the companion.
-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class * { kotlinx.serialization.KSerializer serializer(...); }

-dontwarn java.awt.**
-dontwarn org.slf4j.**
