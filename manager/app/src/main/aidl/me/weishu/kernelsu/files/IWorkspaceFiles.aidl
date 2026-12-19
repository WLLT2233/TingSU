package me.weishu.kernelsu.files;

import android.os.ParcelFileDescriptor;
import android.os.Bundle;
import me.weishu.kernelsu.files.IWorkspaceScript;

interface IWorkspaceFiles {
    // Each item contains a type, size, last modified time, and its unescaped name.
    String[] listPage(String path, int offset) = 0;
    ParcelFileDescriptor openFile(String path) = 1;
    Bundle operate(String operation, String path, String value) = 2;
    ParcelFileDescriptor openOutput(String path, boolean create) = 3;
    IWorkspaceScript startScript(String path, in String[] arguments, boolean shell, in ParcelFileDescriptor stdin,
        in ParcelFileDescriptor stdout, IBinder owner) = 4;
    void destroy() = 16777114;
}
