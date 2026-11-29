# R8 rules for SplitRupee release builds.
#
# The app avoids reflection-heavy libraries (no Room, Gson, WorkManager): data is saved with
# Android's built-in org.json and mapped by hand, so R8 can't break serialization.
# The rules below cover the few places that still rely on names or reflection.

# ViewModels are created by reflection through the default ViewModelProvider factory
# (AndroidViewModel needs its (Application) constructor). androidx.lifecycle ships similar rules;
# these are kept explicitly so a launch crash can't happen if that changes.
-keep class * extends androidx.lifecycle.ViewModel { <init>(...); }

# SplitType is saved to disk by its name (SplitType.valueOf / .name), so keep enum names.
-keepclassmembers enum com.splitrupee.domain.** { *; }

# Keep line numbers in crash stack traces readable.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
