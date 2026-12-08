# Regras ProGuard/R8 (minify desativado na Fase 1).
-keepattributes *Annotation*, InnerClasses
-dontwarn org.jspecify.annotations.**
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
