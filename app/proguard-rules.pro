# Keep line numbers & source file metadata for readable crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep Firestore data models used via DocumentSnapshot.toObject() / toObjects()
-keep class com.example.online.** { *; }

# Keep Google Play Billing Library interfaces & parcelables
-keep class com.android.billingclient.api.** { *; }

# Keep Google Mobile Ads & UMP SDK public callbacks
-keep public class com.google.android.gms.ads.** { public *; }
-keep class com.google.android.ump.** { *; }

# Keep AndroidX Credential Manager / Google ID classes used reflectively
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
