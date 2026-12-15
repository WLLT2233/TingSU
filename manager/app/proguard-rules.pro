# Protobuf
-shrinkunusedprotofields

# Commons-compress
-dontwarn com.github.luben.zstd.**

# COUI 2.1.0 contains an unused MaterialKolor 5 seed calculator. The manager
# only provides Colors directly; the unreachable calculator is removed by R8.
-dontwarn com.materialkolor.scheme.DynamicScheme
-dontwarn com.materialkolor.scheme.DynamicScheme$Platform

# These entrypoints are started by Android app_process.
-keep class rikka.shizuku.server.ShizukuService {
    public static void main(java.lang.String[]);
}
-keep class moe.shizuku.starter.ServiceStarter {
    public static void main(java.lang.String[]);
}
-keep class me.weishu.kernelsu.tingbridge.adb.PairingContext {
    native <methods>;
}
