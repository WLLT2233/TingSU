package me.weishu.kernelsu.files;

import android.os.ParcelFileDescriptor;

interface IWorkspaceFiles {
    // Pages use a sorted snapshot, with each directory name prefixed by D or F.
    String[] listPage(String path, int offset) = 0;
    ParcelFileDescriptor openFile(String path) = 1;
    void destroy() = 16777114;
}
