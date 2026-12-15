# Keep Shizuku UserService & Root app_process bridge entry points
-keep class com.desktouchpad.uhid.UhidUserService { *; }
-keep class com.desktouchpad.uhid.RootUhidBridge { *; }
-keep class com.desktouchpad.uhid.IUhidMouseService$** { *; }
