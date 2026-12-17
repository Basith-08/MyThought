# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# Ktor resolves its HTTP engine via ServiceLoader (META-INF/services), which
# R8 doesn't see as a reference and would otherwise strip.
-keep interface io.ktor.client.HttpClientEngineContainer
-keep class * implements io.ktor.client.HttpClientEngineContainer { *; }

# Room instantiates WorkManager's generated database via getDeclaredConstructor().
# Retain this exact no-arg constructor in optimized release APKs.
-keep class androidx.work.impl.WorkDatabase_Impl {
    public <init>();
}