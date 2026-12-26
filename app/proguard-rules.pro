
# Google's scanner finds these classes by name, from the manifest, and calls their empty constructor.
# Shrinking removed that constructor, and "Scan page" crashed.
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
