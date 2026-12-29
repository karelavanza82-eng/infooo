# Project-specific R8 rules. AndroidX, Compose and Kotlin ship their own consumer rules;
# the app itself uses no reflection or name-based loading, so nothing extra is kept.

# Keep AGP's aggressive class repackaging and access widening explicit.
-repackageclasses
-allowaccessmodification

# Release only: remove Kotlin Intrinsics null checks, including parameter checks.
# Invalid nulls from Java/platform code may fail later instead of at the boundary.
-processkotlinnullchecks remove

# Control Center: Shell.run calls Shizuku.newProcess by reflection.
-keep class rikka.shizuku.Shizuku { *; }

# Recents switcher: hidden-API access through Shizuku.
-keep class org.lsposed.hiddenapibypass.** { *; }
-keep class rikka.shizuku.ShizukuBinderWrapper { *; }
-keep class rikka.shizuku.SystemServiceHelper { *; }
-dontwarn org.lsposed.hiddenapibypass.**


# Depth Effect (ML Kit subject segmentation via Google Play services).
# The ML Kit thin client talks to the Play services module through AIDL/Parcel stubs, Dynamite class loading
# and ComponentRegistrar names read from the manifest. Under R8 full mode + -repackageclasses those get
# renamed/stripped, and segmenter.process() then fails with
# "Attempt to read from field 'zf6 s86.a' on a null object". Keep them untouched.
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.** { *; }
-keep class com.google.firebase.components.** { *; }
-keep class * implements com.google.firebase.components.ComponentRegistrar { *; }
-keep class * implements com.google.android.gms.common.api.OptionalModuleApi { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**

# Izin tangkap layar lewat Shizuku (dipanggil lewat refleksi)
-keep class rikka.shizuku.Shizuku { *; }
