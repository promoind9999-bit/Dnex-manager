# DNEX Manager ProGuard rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class com.dnex.manager.domain.model.** { *; }
-dontwarn java.nio.file.**
