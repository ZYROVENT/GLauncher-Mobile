# Arquitecturas objetivo: ARM64 (dispositivos modernos), ARM32 (gama baja/media),
# x86_64 (emuladores, Chromebooks). Se excluye x86 puro (ya casi no existe).
APP_ABI := arm64-v8a armeabi-v7a x86_64

# C++17 con STL compartida (menos tamaño que _static cuando hay varios .so)
APP_STL := c++_shared
APP_CPPFLAGS := -std=c++17

# Nivel de API mínimo (igual al minSdk del build.gradle)
APP_PLATFORM := android-24

# Máxima optimización de velocidad + eliminación de código muerto
APP_CFLAGS   := -O3 -fvisibility=hidden -ffunction-sections -fdata-sections
APP_LDFLAGS  := -Wl,--gc-sections

# Generar info de depuración solo en debug; release queda limpio y pequeño
APP_OPTIM := release
