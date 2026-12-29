package com.infend.gctuneadb;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import rikka.shizuku.Shizuku;

public final class InstallerActivity extends Activity {
    private static final int PICK=71,SH=72;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private TextView status,selected;
    private Button pick,install;
    private Switch advanced,test,grant;
    private Uri uri;
    private String name;
    private volatile boolean busy,closed;
    private boolean bound,waiting;
    private Shizuku.UserServiceArgs args;
    private final BroadcastReceiver results=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){show(i.getStringExtra("result"));}};
    private final Shizuku.OnRequestPermissionResultListener permission=(code,result)->ui.post(()->{
        if(code!=SH||!waiting||closed)return;
        if(result==PackageManager.PERMISSION_GRANTED)startExtended();else finish("Доступ Shizuku не предоставлен");
    });
    private final ServiceConnection conn=new ServiceConnection(){
        public void onServiceConnected(ComponentName n,IBinder b){
            if(!waiting||closed)return;waiting=false;
            final Uri source=uri;final String fileName=name;final boolean t=test.isChecked(),g=grant.isChecked();
            worker.execute(()->{
                File dir=new File(getCacheDir(),"install-"+UUID.randomUUID());String message;
                ArrayList<ParcelFileDescriptor> descriptors=new ArrayList<>();
                try{
                    List<File> list=stage(source,fileName,dir);
                    long[] lengths=new long[list.size()];
                    for(int i=0;i<list.size();i++){File f=list.get(i);lengths[i]=f.length();descriptors.add(ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY));}
                    message=IApkInstallService.Stub.asInterface(b).install(descriptors.toArray(new ParcelFileDescriptor[0]),lengths,t,g);
                }catch(Exception e){message="Ошибка: "+e.getMessage();}
                finally{for(ParcelFileDescriptor fd:descriptors)try{fd.close();}catch(IOException ignored){}cleanup(dir);}
                String result=message;ui.post(()->finish(result));
            });
        }
        public void onServiceDisconnected(ComponentName n){if(busy)finish("Shizuku отключён. Проверь результат в Android.");}
    };
    @android.annotation.SuppressLint("UnspecifiedRegisterReceiverFlag")
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.BLACK);getWindow().setNavigationBarColor(Color.BLACK);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(Color.BLACK);
        scroll.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(20),dp(20),dp(20),dp(24));scroll.addView(box);setContentView(scroll);
        button(box,"‹ Назад",()->{if(!busy)finish();});
        label(box,"Установщик APK",26,Color.WHITE);
        label(box,"APK · APKS · XAPK · APKM",15,0xffaaaaaa);
        selected=label(box,"Файл не выбран",16,Color.WHITE);
        pick=button(box,"Выбрать файл",this::pick);
        label(box,"Параметры установки",20,0xff80cbc4);
        advanced=toggle(box,"Расширенный режим Shizuku (ADB)");
        test=toggle(box,"Разрешить test-сборки");
        grant=toggle(box,"Выдать запрошенные runtime-разрешения");
        test.setEnabled(false);grant.setEnabled(false);
        advanced.setOnCheckedChangeListener((b,checked)->{test.setEnabled(checked&&!busy);grant.setEnabled(checked&&!busy);if(!checked){test.setChecked(false);grant.setChecked(false);}});
        label(box,"Обычный режим запрашивает подтверждение Android. Расширенный режим устанавливает только после твоего подтверждения. Подпись и ограничения Android сохраняются.",14,0xffaaaaaa);
        install=button(box,"Установить",this::confirm);install.setEnabled(false);
        status=label(box,getSharedPreferences("installer",0).getString("result","Готов к работе"),15,0xff80cbc4);status.setTextIsSelectable(true);
        label(box,"Архивы: один совместимый комплект APK, без OBB. Многовариантные наборы могут потребовать ручного выбора подходящих файлов.",13,0xffaaaaaa);
        args=new Shizuku.UserServiceArgs(new ComponentName(this,ApkInstallService.class)).daemon(false).processNameSuffix("apk_install").version(3);
        Shizuku.addRequestPermissionResultListener(permission);
        if(Build.VERSION.SDK_INT>=33)registerReceiver(results,new IntentFilter("com.infend.gctuneadb.INSTALL_RESULT"),Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(results,new IntentFilter("com.infend.gctuneadb.INSTALL_RESULT"));
        Intent i=getIntent();if(Intent.ACTION_VIEW.equals(i.getAction())&&i.getData()!=null)select(i.getData());
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView label(LinearLayout b,String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextColor(color);t.setTextSize(size);t.setPadding(0,dp(9),0,dp(9));b.addView(t);return t;}
    private Button button(LinearLayout b,String title,Runnable r){Button v=new Button(this);v.setText(title);v.setAllCaps(false);v.setTextColor(Color.WHITE);v.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff292929));v.setOnClickListener(w->r.run());b.addView(v,new LinearLayout.LayoutParams(-1,-2));return v;}
    private Switch toggle(LinearLayout b,String title){Switch v=new Switch(this);v.setText(title);v.setTextColor(Color.WHITE);v.setPadding(0,dp(12),0,dp(12));b.addView(v,new LinearLayout.LayoutParams(-1,-2));return v;}
    private void pick(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);try{startActivityForResult(i,PICK);}catch(Exception e){show("Не удалось открыть выбор файла");}}
    @Override protected void onActivityResult(int req,int code,Intent data){super.onActivityResult(req,code,data);if(req==PICK&&code==RESULT_OK&&data!=null&&data.getData()!=null)select(data.getData());}
    private void select(Uri value){
        uri=null;name=null;selected.setText("Файл не выбран");install.setEnabled(false);
        if(!"content".equals(value.getScheme())){show("Нужен файл из системного проводника");return;}
        String displayName=null;
        try(Cursor c=getContentResolver().query(value,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())displayName=c.getString(0);}catch(Exception ignored){}
        if(displayName==null)displayName="package.apk";
        String n=displayName.toLowerCase(Locale.ROOT);
        if(!(n.endsWith(".apk")||n.endsWith(".apks")||n.endsWith(".xapk")||n.endsWith(".apkm"))){show("Формат не поддерживается");return;}
        uri=value;name=displayName;selected.setText(name);install.setEnabled(true);show("Файл выбран");
    }
    private void confirm(){
        if(busy||uri==null)return;
        if(!advanced.isChecked()&&!getPackageManager().canRequestPackageInstalls()){
            new AlertDialog.Builder(this).setTitle("Разрешение установки").setMessage("Разреши Android устанавливать приложения из этого источника, затем снова нажми «Установить».").setNegativeButton("Отмена",null).setPositiveButton("Настройки",(d,w)->{try{startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));}catch(Exception e){show("Настройки недоступны");}}).show();return;
        }
        String options=advanced.isChecked()?"Shizuku ADB"+(test.isChecked()?" · test APK":"")+(grant.isChecked()?" · runtime-разрешения":""):"Системный установщик Android";
        new AlertDialog.Builder(this).setTitle("Установить выбранное приложение?").setMessage(name+"\n"+options+"\nУстанавливай APK только из доверенного источника.").setNegativeButton("Отмена",null).setPositiveButton("Установить",(d,w)->{setBusy(true);show("Подготовка установки…");if(advanced.isChecked())authorize();else ordinary();}).show();
    }
    private void authorize(){
        try{
            if(!Shizuku.pingBinder()||Shizuku.isPreV11()){finish("Запусти актуальный Shizuku через беспроводную отладку");return;}
            waiting=true;
            ui.postDelayed(()->{if(waiting&&!closed)finish("Shizuku не ответил");},30000);
            if(Shizuku.checkSelfPermission()==PackageManager.PERMISSION_GRANTED)startExtended();else if(Shizuku.shouldShowRequestPermissionRationale())finish("Разреши приложение в Shizuku");else Shizuku.requestPermission(SH);
        }catch(Exception e){finish("Ошибка Shizuku: "+e);}
    }
    private void startExtended(){if(!waiting||closed)return;try{if(Shizuku.getUid()!=2000){finish("Требуется режим ADB UID 2000");return;}bound=true;Shizuku.bindUserService(args,conn);show("Подключение к установщику Shizuku…");}catch(Exception e){finish("Ошибка: "+e);}}
    private List<File> stage(Uri u,String file,File dir)throws IOException{
        InputStream in=getContentResolver().openInputStream(u);if(in==null)throw new IOException("Не удалось прочитать файл");
        try(InputStream source=in){return ApkStaging.prepare(source,file,dir);}
    }
    private void ordinary(){
        final Uri source=uri;final String fileName=name;
        worker.execute(()->{
            File dir=new File(getCacheDir(),"install-"+UUID.randomUUID());PackageInstaller pi=getPackageManager().getPackageInstaller();int id=-1;
            try{
                List<File> list=stage(source,fileName,dir);
                PackageInstaller.SessionParams params=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                long bytes=0;for(File f:list)bytes+=f.length();params.setSize(bytes);
                if(Build.VERSION.SDK_INT>=31)params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED);
                id=pi.createSession(params);
                try(PackageInstaller.Session session=pi.openSession(id)){
                    byte[] b=new byte[65536];
                    for(int i=0;i<list.size();i++){File f=list.get(i);try(InputStream in=new FileInputStream(f);OutputStream out=session.openWrite("part"+i+".apk",0,f.length())){int n;while((n=in.read(b))!=-1)out.write(b,0,n);session.fsync(out);}}
                    Intent callback=new Intent(this,InstallResultReceiver.class).setAction("com.infend.gctuneadb.PACKAGE_SESSION");
                    int flags=PendingIntent.FLAG_UPDATE_CURRENT;if(Build.VERSION.SDK_INT>=31)flags|=PendingIntent.FLAG_MUTABLE;
                    session.commit(PendingIntent.getBroadcast(this,id,callback,flags).getIntentSender());id=-1;
                }
                ui.post(()->{if(!closed){setBusy(false);show("Файлы переданы Android. Подтверди установку в системном окне.");}});
            }catch(Exception e){if(id>=0)try{pi.abandonSession(id);}catch(Exception ignored){}ui.post(()->finish("Ошибка: "+e.getMessage()));}
            finally{cleanup(dir);}
        });
    }
    private static void cleanup(File dir){File[] list=dir.listFiles();if(list!=null)for(File f:list)f.delete();dir.delete();}
    private void setBusy(boolean b){busy=b;pick.setEnabled(!b);install.setEnabled(!b&&uri!=null);advanced.setEnabled(!b);test.setEnabled(!b&&advanced.isChecked());grant.setEnabled(!b&&advanced.isChecked());}
    private void show(String s){if(!closed&&status!=null)status.setText(s);}
    private void finish(String s){waiting=false;if(bound){bound=false;try{Shizuku.unbindUserService(args,conn,true);}catch(Exception ignored){}}if(!closed){setBusy(false);show(s);getSharedPreferences("installer",0).edit().putString("result",s).apply();}}
    @Override protected void onDestroy(){closed=true;waiting=false;ui.removeCallbacksAndMessages(null);Shizuku.removeRequestPermissionResultListener(permission);unregisterReceiver(results);if(bound)try{Shizuku.unbindUserService(args,conn,true);}catch(Exception ignored){}worker.shutdownNow();super.onDestroy();}
}
