# Car App Library
-keep class androidx.car.app.** { *; }
-keep class com.polostream.car.** { *; }

# WebView JavaScript interfaces
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
