# No obfuscation (AV/Play-review friendly). Keep RootEncoder + serialization.
-dontobfuscate
-keep class com.pedro.** { *; }
-keep class com.sushanka.pocketcast.net.** { *; }
-keepattributes *Annotation*, Signature
