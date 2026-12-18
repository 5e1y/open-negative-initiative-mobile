# The engine is reached through JNA, which finds its classes, fields and callbacks by reflection: none renamed.
-keep class com.sun.jna.** { *; }
-keep class * extends com.sun.jna.Structure { *; }
-keep class * implements com.sun.jna.Callback { *; }
-keep class * implements com.sun.jna.Library { *; }
-dontwarn java.awt.**
-dontwarn com.sun.jna.**
# The UniFFI bindings, generated and checked against the Rust side, kept whole.
-keep class uniffi.** { *; }
