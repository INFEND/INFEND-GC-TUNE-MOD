package com.infend.gctuneadb;
import android.os.ParcelFileDescriptor;
interface IApkInstallService {
    String install(in ParcelFileDescriptor[] files, in long[] lengths, boolean testBuild, boolean grantRuntime) = 0;
    void destroy() = 16777114;
}
