# Keep ARCore and AlienInvaders classes intact if ProGuard is later enabled.
-keep class com.google.ar.core.** { *; }
-keep class com.alieninvaders.core.** { *; }
-keep class com.alieninvaders.ar.** { *; }
