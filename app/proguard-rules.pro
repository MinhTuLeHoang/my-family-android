# Keep BuildConfig version fields
-keep class com.minhtu.myfamily.BuildConfig { *; }

# ZXing core (QR decoding & generation)
-dontwarn com.google.zxing.**

# ML Kit Barcode Scanning (bundled)
-dontwarn com.google.mlkit.**
