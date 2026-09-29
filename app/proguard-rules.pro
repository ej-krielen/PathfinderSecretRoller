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

# Readable stack traces in Play Console (with mapping.txt), without real file names
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Generics and annotations: required for Gson TypeToken and Firestore
-keepattributes Signature,*Annotation*,InnerClasses,EnclosingMethod

# Models serialized via Gson (local storage) and Firestore (online sessions):
# keep class names, fields, getters/setters, no-arg constructors and enum constants intact,
# so data saved by earlier unminified versions can still be read after updating
-keep class nl.rekijan.pathfindersecretroller.core.model.** { *; }