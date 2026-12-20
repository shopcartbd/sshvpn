# Keep rules for code that is reached by reflection or by native/Go bindings.
# Without these, R8 strips classes the engines load by name.

# JSch (SSH) loads cipher, key-exchange and MAC classes by name from its config.
-keep class com.jcraft.jsch.** { *; }
-dontwarn com.jcraft.jsch.**

# Optional crypto providers that JSch can use; the app does not ship them.
-dontwarn org.bouncycastle.**
-dontwarn net.i2p.crypto.eddsa.**
-dontwarn com.google.crypto.tink.**
-dontwarn org.slf4j.**

# Xray core (libv2ray) and gomobile bindings call back into Java/Kotlin by name.
-keep class libv2ray.** { *; }
-keep class go.** { *; }
-keep class com.v2ray.** { *; }
-dontwarn go.**
-dontwarn libv2ray.**

# Keep the app's own classes so their names stay stable in logs and Android components.
-keep class com.ciphertunnel.app.** { *; }
