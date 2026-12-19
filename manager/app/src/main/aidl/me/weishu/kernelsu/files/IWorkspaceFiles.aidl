package me.weishu.kernelsu.files;

import android.os.ParcelFileDescriptor;
import android.os.Bundle;

interface IWorkspaceFiles {
    // Each item contains a type, size, last modified time, and its unescaped name.
    String[] listPage(String path, int offset) = 0;
    ParcelFileDescriptor openFile(String path) = 1;
    Bundle operate(String operation, String path, String value) = 2;
    ParcelFileDescriptor openOutput(String path, boolean create) = 3;
    void destroy() = 16777114;
}
