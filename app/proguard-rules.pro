# O projeto inicial usa somente APIs Android/AndroidX. Regras específicas
# deverão ser adicionadas quando a camada de rede for integrada.

# O PdfBox cria algumas classes pelo nome, o que a compactação não enxerga.
-keep class com.tom_roush.** { *; }

# Decodificador JPEG2000 opcional do PdfBox; não é usado para extrair texto.
-dontwarn com.gemalto.jp2.**
