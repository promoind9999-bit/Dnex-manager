# NexVault ProGuard rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class com.nexvault.files.domain.model.** { *; }
-dontwarn java.nio.file.**
