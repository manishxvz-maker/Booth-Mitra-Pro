# Conservative keep rules for optional ML Kit / delegated barcode scanner and linked ZXing/osmdroid.
# Release R8 verification remains pending; Debug build does not exercise shrinking.
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_** { *; }
-keep class com.google.zxing.** { *; }
-keep class org.osmdroid.** { *; }
