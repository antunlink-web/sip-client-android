# Linphone SDK: nativni kod (JNI) poziva Java klase i metode po imenu
-keep class org.linphone.** { *; }
-keep interface org.linphone.** { *; }
-dontwarn org.linphone.**

# Naši listeneri koje Linphone poziva iz nativnog koda
-keep class * extends org.linphone.core.CoreListenerStub { *; }
-keep class * extends org.linphone.core.ChatMessageListenerStub { *; }
-keep class * implements org.linphone.core.CoreListener { *; }
-keep class * implements org.linphone.core.ChatMessageListener { *; }

# ZXing skener
-keep class com.journeyapps.barcodescanner.** { *; }
-dontwarn com.google.zxing.**

# Ostavi brojeve redaka u stack traceovima (lakše otkrivanje grešaka)
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
