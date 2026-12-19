# Minification is disabled for now. Rules kept for a future release build.
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class com.gharledger.app.**$$serializer { *; }
-keepclassmembers class com.gharledger.app.** { *** Companion; }
