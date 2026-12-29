package com.infend.gctuneadb;
import android.os.Process;
import java.util.concurrent.TimeUnit;
/** Only the fixed permission grant for this application, authorized by the user. */
public final class GrantService extends IGrantService.Stub {
    public GrantService() {}
    @Override public String grantOwnSettingsPermission() {
        if (Process.myUid() != 2000) return "Требуется Shizuku через ADB (UID 2000).";
        java.lang.Process p = null;
        try {
            p = new ProcessBuilder("/system/bin/pm","grant","com.infend.gctuneadb","android.permission.WRITE_SECURE_SETTINGS").redirectErrorStream(true).start();
            if (!p.waitFor(8, TimeUnit.SECONDS)) { p.destroyForcibly(); return "Превышено время ожидания."; }
            byte[] b = new byte[4096]; int n = p.getInputStream().read(b);
            String output = n > 0 ? new String(b,0,n,java.nio.charset.StandardCharsets.UTF_8) : "";
            return p.exitValue()==0 ? "pm grant: OK" : "pm grant: ошибка "+p.exitValue()+"\n"+output;
        } catch(Exception e) { return "Ошибка: "+e; }
        finally { if(p!=null && p.isAlive()) p.destroyForcibly(); }
    }
    @Override public void destroy() { System.exit(0); }
}
