package com.infend.gctuneadb;
import android.Manifest;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;

public final class UpdateCheckJob extends JobService {
    private static final int ID=6021,NOTIFICATION=6022;
    private static final String CHANNEL="gctune_updates",REPO="INFEND/INFEND-GC-TUNE-MOD";
    private volatile Thread thread;
    private volatile boolean stopped;
    static boolean schedule(Context c,long hours){
        JobScheduler js=c.getSystemService(JobScheduler.class);
        if(js==null)return false;
        if(hours==0){js.cancel(ID);return true;}
        if(hours!=6&&hours!=12&&hours!=24)return false;
        try{return js.schedule(new JobInfo.Builder(ID,new ComponentName(c,UpdateCheckJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(hours*60*60*1000).setPersisted(true).build())==JobScheduler.RESULT_SUCCESS;}
        catch(Exception e){return false;}
    }
    @Override public boolean onStartJob(JobParameters p){
        stopped=false;
        Thread t=new Thread(()->{
            boolean retry=false;
            try{check();}catch(IOException e){retry=true;}catch(Exception ignored){}
            if(!stopped&&thread==Thread.currentThread())jobFinished(p,retry);
        },"gctune-update-check");thread=t;t.start();return true;
    }
    @Override public boolean onStopJob(JobParameters p){stopped=true;Thread t=thread;thread=null;if(t!=null)t.interrupt();return true;}
    private static long[] version(String tag){
        if(tag==null||!tag.matches("v?[0-9]{1,8}\\.[0-9]{1,8}\\.[0-9]{1,8}"))return null;
        String[] parts=tag.replaceFirst("^v","").split("\\.");return new long[]{Long.parseLong(parts[0]),Long.parseLong(parts[1]),Long.parseLong(parts[2])};
    }
    private static boolean newer(String a,String b){
        long[] x=version(a),y=version(b);if(x==null||y==null)return false;
        for(int i=0;i<3;i++){if(x[i]!=y[i])return x[i]>y[i];}return false;
    }
    private void check()throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL("https://api.github.com/repos/"+REPO+"/releases/latest").openConnection();
        c.setConnectTimeout(10000);c.setReadTimeout(15000);c.setRequestProperty("User-Agent","INFEND-GCTune");c.setRequestProperty("Accept","application/vnd.github+json");
        JSONObject data;
        try{
            int status=c.getResponseCode();if(status==404)return;if(status!=200)throw new IOException("HTTP "+status);
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(stopped)return;if(out.size()+n>2*1024*1024)throw new IOException("Response limit");out.write(b,0,n);}data=new JSONObject(out.toString("UTF-8"));
            }
        }finally{c.disconnect();}
        if(stopped||data.optBoolean("draft")||data.optBoolean("prerelease"))return;
        String tag=data.getString("tag_name"),current=getPackageManager().getPackageInfo(getPackageName(),0).versionName;
        if(!newer(tag,current))return;
        JSONArray assets=data.getJSONArray("assets");boolean verified=false;
        for(int i=0;i<assets.length();i++){JSONObject a=assets.getJSONObject(i);long size=a.optLong("size",0);if("GC-Tune-ADB-Edition.apk".equals(a.optString("name"))&&a.optString("browser_download_url").startsWith("https://github.com/"+REPO+"/releases/download/")&&a.optString("digest").matches("sha256:[0-9a-fA-F]{64}")&&size>0&&size<=128L*1024*1024){verified=true;break;}}
        if(!verified||stopped)return;
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;
        NotificationManager manager=getSystemService(NotificationManager.class);if(manager==null||!manager.areNotificationsEnabled())return;
        SharedPreferences pref=getSharedPreferences("update_checks",0);if(tag.equals(pref.getString("notified_tag","")))return;
        manager.createNotificationChannel(new NotificationChannel(CHANNEL,"Обновления GC-Tune",NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent pi=PendingIntent.getActivity(this,ID,new Intent(this,UpdateActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification notification=new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.stat_sys_download_done).setContentTitle("GC-Tune "+tag).setContentText("Доступна новая версия. Нажми для проверки и установки.").setContentIntent(pi).setAutoCancel(true).build();
        manager.notify(NOTIFICATION,notification);pref.edit().putString("notified_tag",tag).apply();
    }
}
