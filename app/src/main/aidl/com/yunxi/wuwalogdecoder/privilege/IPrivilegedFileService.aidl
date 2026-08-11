package com.yunxi.wuwalogdecoder.privilege;

import android.os.ParcelFileDescriptor;

interface IPrivilegedFileService {
    void destroy() = 16777114;
    String[] listLogEntries(String directory) = 1;
    ParcelFileDescriptor openLogFile(String path) = 2;
    int getServiceUid() = 3;
}

