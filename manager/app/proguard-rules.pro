# Protobuf
-shrinkunusedprotofields

# Commons-compress
-dontwarn com.github.luben.zstd.**

# COUI 2.1.0 contains an unused MaterialKolor 5 seed calculator. The manager
# only provides Colors directly; the unreachable calculator is removed by R8.
-dontwarn com.materialkolor.scheme.DynamicScheme
-dontwarn com.materialkolor.scheme.DynamicScheme$Platform
