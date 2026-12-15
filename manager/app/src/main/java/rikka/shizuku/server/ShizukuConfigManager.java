package rikka.shizuku.server;

import android.content.pm.PackageInfo;
import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;
import android.system.StructStat;
import android.util.AtomicFile;

import androidx.annotation.Nullable;

import com.google.gson.Gson;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TreeMap;

import rikka.hidden.compat.PackageManagerApis;
import rikka.shizuku.server.util.UserHandleCompat;

public final class ShizukuConfigManager extends ConfigManager {

    private final Gson gson = new Gson();
    private final AtomicFile storage = new AtomicFile(configFile());
    private final ShizukuConfig config = readConfig();

    private static File configFile() {
        int uid = Os.getuid();
        File base = new File(uid == 0 ? "/data/adb" : "/data/user_de/0/com.android.shell");
        File directory = new File(base, ServerConstants.MANAGER_APPLICATION_ID + ".tingbridge");
        try {
            try {
                Os.mkdir(directory.getPath(), 0700);
            } catch (ErrnoException e) {
                if (e.errno != OsConstants.EEXIST) throw e;
            }
            StructStat stat = Os.lstat(directory.getPath());
            if (!OsConstants.S_ISDIR(stat.st_mode) || stat.st_uid != uid || (stat.st_mode & 0077) != 0) {
                throw new SecurityException("Invalid TingBridge authorization directory");
            }
        } catch (ErrnoException e) {
            throw new IllegalStateException("Cannot open TingBridge authorization directory", e);
        }
        return new File(directory, "permissions.json");
    }

    private ShizukuConfig readConfig() {
        try {
            ShizukuConfig stored = gson.fromJson(new String(storage.readFully(), StandardCharsets.UTF_8), ShizukuConfig.class);
            if (stored != null && stored.version == ShizukuConfig.LATEST_VERSION && stored.packages != null) {
                return stored;
            }
        } catch (FileNotFoundException ignored) {
            // First start with this service identity.
        } catch (IOException | RuntimeException e) {
            LOGGER.w(e, "Unable to read TingBridge authorizations");
        }
        return new ShizukuConfig();
    }

    @Nullable
    private Map<String, Long> installedPackages(int uid) {
        var packages = PackageManagerApis.getPackagesForUidNoThrow(uid);
        if (packages.isEmpty()) return null;

        Map<String, Long> identity = new TreeMap<>();
        int userId = UserHandleCompat.getUserId(uid);
        for (String packageName : packages) {
            PackageInfo info = PackageManagerApis.getPackageInfoNoThrow(packageName, 0, userId);
            if (info == null || info.applicationInfo == null || info.applicationInfo.uid != uid) return null;
            identity.put(packageName, info.firstInstallTime);
        }
        return identity;
    }

    @Nullable
    @Override
    public synchronized ShizukuConfig.PackageEntry find(int uid) {
        var installed = installedPackages(uid);
        if (installed == null) return null;
        for (ShizukuConfig.PackageEntry entry : config.packages) {
            if (entry != null && entry.uid == uid && installed.equals(entry.installedPackages)) {
                return entry;
            }
        }
        return null;
    }

    public synchronized void update(int uid, int mask, int value) {
        int flags = value & mask;
        var installed = installedPackages(uid);
        if (flags != 0 && installed == null) {
            throw new IllegalArgumentException("No installed packages for client UID " + uid);
        }
        ShizukuConfig updated = new ShizukuConfig();
        for (ShizukuConfig.PackageEntry entry : config.packages) {
            if (entry != null && entry.uid != uid) updated.packages.add(entry);
        }
        if (flags != 0) updated.packages.add(new ShizukuConfig.PackageEntry(uid, flags, installed));

        FileOutputStream stream = null;
        try {
            stream = storage.startWrite();
            stream.write(gson.toJson(updated).getBytes(StandardCharsets.UTF_8));
            storage.finishWrite(stream);
            config.packages = updated.packages;
        } catch (IOException | RuntimeException e) {
            if (stream != null) storage.failWrite(stream);
            throw new IllegalStateException("Unable to save TingBridge authorizations", e);
        }
    }
}
