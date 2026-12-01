-keep class com.privatekeyboard.ime.CustomKeyboardService { *; }
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}