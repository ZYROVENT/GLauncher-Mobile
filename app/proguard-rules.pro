# ============================================================
# GLauncher — ProGuard / R8 rules
# ============================================================

# --- JNI: nunca renombrar clases/métodos llamados desde C/C++ ---
-keepclasseswithmembernames class * {
    native <methods>;
}

# Mantener toda la clase GameWindow (GameWindow.kt llama a funciones nativas)
-keep class com.zyrovent.glauncher.launch.GameWindow { *; }
-keep class com.zyrovent.glauncher.launch.GameWindow$* { *; }

# --- Clases de datos serializadas (JSON/Supabase) ---
# Si se serializa con kotlinx.serialization o Gson, R8 no debe tocarlas.
-keep class com.zyrovent.glauncher.data.** { *; }

# --- Kotlin: metadata necesaria para reflection interna ---
-keep class kotlin.Metadata { *; }
-keepclassmembers class **$WhenMappings { <fields>; }
-keepclassmembers class kotlin.jvm.internal.DefaultConstructorMarker { <init>(...); }

# --- Coroutines ---
-keepclassmembernames class kotlinx.** {
    volatile <fields>;
}

# --- OkHttp / Retrofit (si se usan internamente por Supabase) ---
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }

# --- Coil (carga de imágenes/GIFs) ---
-dontwarn coil.**

# --- LWJGL / runtime de Minecraft: NO tocar nada del classpath del juego ---
# El juego corre en su propio classloader; R8 no lo ve, pero por si acaso:
-dontwarn org.lwjgl.**
-dontwarn net.minecraft.**

# --- Supabase Ktor client ---
-dontwarn io.ktor.**
-keep class io.ktor.** { *; }

# --- XZ decompressor ---
-keep class org.tukaani.xz.** { *; }

# --- Compose: mantener lambdas y funciones @Composable ---
-keep @androidx.compose.runtime.Composable class * { *; }
-keepclassmembers class * {
    @androidx.compose.runtime.Composable <methods>;
}

# --- BuildConfig ---
-keep class com.zyrovent.glauncher.BuildConfig { *; }

# --- Enums (importantes para when/switch) ---
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# --- Serializable ---
-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}

# Media3/ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
