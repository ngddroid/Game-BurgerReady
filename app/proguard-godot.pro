# Godot looks up its Java side and our plugin by reflection/JNI (docs/GODOT_UPGRADE_PLAN.md §2.3).
-keep class org.godotengine.** { *; }
-keep class com.ngstudio.burgerready.render.godot.BunVoyageBridge { *; }
-keepclassmembers class * { @org.godotengine.godot.plugin.UsedByGodot *; }
-dontwarn org.godotengine.**
