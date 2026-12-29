package com.infend.gctuneadb;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public final class UpdateActivity extends Activity {
    private static final String REPO="INFEND/INFEND-GC-TUNE-MOD";
    private static final String PREFIX="https://github.com/"+REPO+"/releases/download/";
    private static final long MAX=128L*1024*1024;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private TextView result;private Button download,check;private Release release;private boolean closed;
    private static final class Release {String tag,url,digest;long size;}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(Color.BLACK);
        scroll.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(24,24,24,24);scroll.addView(box);setContentView(scroll);
        button(box,"‹ Назад",this::finish);label(box,"Обновления",25);
        label(box,"GitHub Releases · SHA-256 · проверка подписи\nУстановка только после подтверждения Android.",15);
        check=button(box,"Проверить обновления",this::check);
        download=button(box,"Скачать и установить",this::confirm);download.setEnabled(false);
        button(box,"Автоматическая проверка обновлений",this::autoOptions);
        button(box,"Открыть релизы GitHub",()->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/"+REPO+"/releases")));}catch(Exception e){show("Браузер недоступен");}});
        result=label(box,"Нажми «Проверить обновления»",15);result.setTextIsSelectable(true);
    }
    private TextView label(LinearLayout b,String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(Color.WHITE);t.setPadding(0,12,0,12);b.addView(t);return t;}
    private Button button(LinearLayout b,String s,Runnable r){Button v=new Button(this);v.setText(s);v.setAllCaps(false);v.setOnClickListener(w->r.run());b.addView(v);return v;}
    private void autoOptions(){
        String[] options={"Выключить","Каждые 6 часов","Каждые 12 часов","Каждые 24 часа"};
        long[] hours={0,6,12,24};
        new AlertDialog.Builder(this).setTitle("Фоновая проверка релизов").setItems(options,(d,i)->{
            if(i==0){UpdateCheckJob.schedule(this,0);show("Фоновая проверка отключена");return;}
            boolean ok=UpdateCheckJob.schedule(this,hours[i]);
            if(ok&&Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},91);
            show(ok?"Проверка запланирована. Android может отложить её для экономии батареи.":"Не удалось запланировать");
        }).setNegativeButton("Отмена",null).show();
    }
    private HttpURLConnection connection(String address)throws IOException{
        URL u=new URL(address);
        if(!"https".equals(u.getProtocol()))throw new IOException("Небезопасный URL");
        HttpURLConnection c=(HttpURLConnection)u.openConnection();c.setConnectTimeout(12000);c.setReadTimeout(30000);c.setRequestProperty("User-Agent","INFEND-GCTune-Updater");return c;
    }
    private String json(String address)throws Exception{
        HttpURLConnection c=connection(address);c.setRequestProperty("Accept","application/vnd.github+json");
        try{if(c.getResponseCode()!=200)throw new IOException("GitHub HTTP "+c.getResponseCode());
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>2*1024*1024)throw new IOException("Ответ слишком большой");out.write(buf,0,n);}return out.toString("UTF-8");}
        }finally{c.disconnect();}
    }
    private void check(){
        release=null;download.setEnabled(false);check.setEnabled(false);show("Проверка GitHub…");
        worker.execute(()->{
            Release found=null;String msg;
            try{
                JSONObject obj=new JSONObject(json("https://api.github.com/repos/"+REPO+"/releases/latest"));String tag=obj.getString("tag_name");
                JSONArray assets=obj.getJSONArray("assets");
                for(int i=0;i<assets.length();i++){JSONObject a=assets.getJSONObject(i);String n=a.getString("name"),url=a.getString("browser_download_url"),digest=a.optString("digest","");long size=a.getLong("size");
                    if(n.equals("GC-Tune-ADB-Edition.apk")&&url.startsWith(PREFIX)&&digest.matches("sha256:[0-9a-fA-F]{64}")&&size>0&&size<=MAX){found=new Release();found.tag=tag;found.url=url;found.digest=digest.substring(7);found.size=size;break;}}
                if(found==null)throw new IOException("Нет подписанного APK с SHA-256 в последнем релизе");
                msg="Доступен релиз "+found.tag+" · "+found.size+" байт. Версия и подпись проверяются перед установкой.";
            }catch(Exception e){msg="Проверка не завершена: "+e.getMessage();}
            Release r=found;String text=msg;runOnUiThread(()->{if(closed)return;release=r;show(text);check.setEnabled(true);download.setEnabled(r!=null);});
        });
    }
    private void confirm(){
        if(release==null)return;
        if(!getPackageManager().canRequestPackageInstalls()){
            try{startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));}catch(Exception e){show("Разрешение установки недоступно");}
            show("Разреши установку из этого источника и повтори.");return;
        }
        Release r=release;new AlertDialog.Builder(this).setTitle("Проверить и установить "+r.tag+"?").setNegativeButton("Отмена",null).setPositiveButton("Продолжить",(d,w)->fetch(r)).show();
    }
    private static String hex(byte[] bytes){StringBuilder b=new StringBuilder();for(byte x:bytes)b.append(String.format(Locale.ROOT,"%02x",x&255));return b.toString();}
    private long version(PackageInfo p){return Build.VERSION.SDK_INT>=28?p.getLongVersionCode():p.versionCode;}
    private Set<String> certs(PackageInfo p)throws Exception{
        Signature[] a=Build.VERSION.SDK_INT>=28?(p.signingInfo==null?null:p.signingInfo.getApkContentsSigners()):p.signatures;
        if(a==null||a.length==0)throw new IOException("Нет сертификата");Set<String> set=new HashSet<>();for(Signature s:a)set.add(hex(MessageDigest.getInstance("SHA-256").digest(s.toByteArray())));return set;
    }
    private void fetch(Release r){
        check.setEnabled(false);download.setEnabled(false);show("Скачивание и проверка…");
        worker.execute(()->{
            File file=null;int id=-1;PackageInstaller installer=getPackageManager().getPackageInstaller();
            try{
                file=File.createTempFile("update-",".apk",getCacheDir());MessageDigest digest=MessageDigest.getInstance("SHA-256");HttpURLConnection c=connection(r.url);
                try{if(c.getResponseCode()!=200||!"https".equals(c.getURL().getProtocol()))throw new IOException("Ошибка загрузки");
                    try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(file)){byte[] b=new byte[65536];long count=0;int n;while((n=in.read(b))!=-1){count+=n;if(count>r.size||count>MAX)throw new IOException("Неверный размер");digest.update(b,0,n);out.write(b,0,n);}if(count!=r.size)throw new IOException("Неполная загрузка");}
                }finally{c.disconnect();}
                if(!hex(digest.digest()).equalsIgnoreCase(r.digest))throw new IOException("SHA-256 не совпадает");
                int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
                PackageInfo apk=getPackageManager().getPackageArchiveInfo(file.getAbsolutePath(),flags),installed=getPackageManager().getPackageInfo(getPackageName(),flags);
                if(apk==null||!getPackageName().equals(apk.packageName))throw new IOException("Неверный пакет");
                if(version(apk)<=version(installed))throw new IOException("Установлена такая же или более новая версия");
                if(!certs(apk).equals(certs(installed)))throw new IOException("Подпись отличается. Обновление поверх текущей сборки невозможно.");
                if(closed)throw new IOException("Экран закрыт");
                PackageInstaller.SessionParams params=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                params.setAppPackageName(getPackageName());params.setSize(file.length());
                if(Build.VERSION.SDK_INT>=31)params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED);
                id=installer.createSession(params);
                try(PackageInstaller.Session session=installer.openSession(id);InputStream in=new FileInputStream(file);OutputStream out=session.openWrite("base.apk",0,file.length())){
                    byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);session.fsync(out);out.close();
                    Intent callback=new Intent(this,InstallResultReceiver.class).setAction("com.infend.gctuneadb.UPDATE_SESSION");
                    int pendingFlags=PendingIntent.FLAG_UPDATE_CURRENT;if(Build.VERSION.SDK_INT>=31)pendingFlags|=PendingIntent.FLAG_MUTABLE;
                    session.commit(PendingIntent.getBroadcast(this,id,callback,pendingFlags).getIntentSender());id=-1;
                }
                runOnUiThread(()->show("APK проверен. Подтверди обновление в Android."));
            }catch(Exception e){if(id>=0)try{installer.abandonSession(id);}catch(Exception ignored){}String error="Ошибка: "+e.getMessage();runOnUiThread(()->show(error));}
            finally{if(file!=null)file.delete();runOnUiThread(()->{if(!closed){check.setEnabled(true);download.setEnabled(release!=null);}});}
        });
    }
    private void show(String s){if(!closed&&result!=null)result.setText(s);}
    @Override protected void onDestroy(){closed=true;worker.shutdownNow();super.onDestroy();}
}
