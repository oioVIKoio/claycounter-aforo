# Reglas básicas de ProGuard para OkHttp y DataStore
-keepattributes *Annotation*
-keepclassmembers class * {
    @org.json.* <fields>;
    @org.json.* <methods>;
}
