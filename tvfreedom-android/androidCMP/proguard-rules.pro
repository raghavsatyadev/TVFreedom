# Release R8 rules. Libraries ship their own consumer rules; these cover what they cannot see.

# Conscrypt (libadb loads it by reflection for TLS pairing) keeps itself: conscrypt-android's
# consumer rules already hold `-keep class org.conscrypt.** { *; }`, so it is not repeated here.
# libadb itself has no rules and no JNI: it reflects only on Conscrypt and platform classes, never
# on its own, so io.github.muntashirakon.adb.** is shrunk normally.
# bcpkix builds the ADB key certificate; BouncyCastle looks its algorithm implementations up by
# name, which lives in these provider packages. The rest of BouncyCastle is reached statically.
-keep class org.bouncycastle.jcajce.provider.** { *; }
-keep class org.bouncycastle.jce.provider.** { *; }
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn javax.naming.**

# ML Kit (QR pairing) finds its registrars by name and builds them through the no-argument
# constructor; full-mode R8 drops it ("NoSuchMethodException ... Registrar.<init>").
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }

-renamesourcefileattribute SourceFile

-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
