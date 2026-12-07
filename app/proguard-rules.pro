# Kotlin metadata is retained by the default AGP rules.
# Add app-specific release shrinking rules here as features are introduced.

# PDFBox-Android loads font and cmap resources reflectively while extracting text.
-keep class com.tom_roush.pdfbox.** { *; }
-dontwarn com.tom_roush.pdfbox.**
