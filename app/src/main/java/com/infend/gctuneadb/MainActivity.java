package com.infend.gctuneadb;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import rikka.shizuku.Shizuku;

public final class MainActivity extends Activity {
    private static final int ACCENT=0xff80cbc4,REQUEST=101;
    private static final String[] KEYS={Settings.Global.WINDOW_ANIMATION_SCALE,Settings.Global.TRANSITION_ANIMATION_SCALE,Settings.Global.ANIMATOR_DURATION_SCALE};
    private static final String[] DISPLAY_KEYS={Settings.System.FONT_SCALE,Settings.System.SCREEN_OFF_TIMEOUT,Settings.System.ACCELEROMETER_ROTATION,Settings.System.SCREEN_BRIGHTNESS_MODE};
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private LinearLayout content;
    private TextView status,result,scales,display;
    private boolean pending,binding,closed;
    private int attempt;
    private Shizuku.UserServiceArgs args;
    private final Shizuku.OnRequestPermissionResultListener permissionListener=(code,grant)->ui.post(()->{
        if(closed||code!=REQUEST||!pending)return;
        if(grant==PackageManager.PERMISSION_GRANTED)connect();else finishGrant("Доступ Shizuku не предоставлен.");
    });
    private final Shizuku.OnBinderReceivedListener received=()->ui.post(this::refresh);
    private final Shizuku.OnBinderDeadListener dead=()->ui.post(()->{if(pending)finishGrant("Shizuku отключён.");else refresh();});
    private final ServiceConnection connection=new ServiceConnection(){
        @Override public void onServiceConnected(ComponentName n,IBinder binder){
            if(!pending||closed)return;
            final int id=attempt;
            worker.execute(()->{
                String msg;
                try{msg=IGrantService.Stub.asInterface(binder).grantOwnSettingsPermission();}
                catch(Exception e){msg="Ошибка службы: "+e;}
                final String text=msg;
                ui.post(()->{if(!closed&&pending&&id==attempt)finishGrant(text);});
            });
        }
        @Override public void onServiceDisconnected(ComponentName n){if(pending)finishGrant("Служба отключена.");}
    };
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.BLACK);getWindow().setNavigationBarColor(Color.BLACK);
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(Color.BLACK);scroll.setFillViewport(true);
        scroll.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.setPadding(dp(18),dp(16),dp(18),dp(24));scroll.addView(content);setContentView(scroll);
        label("INFEND · GC-Tune ADB Edition",25,Color.WHITE);
        label("0.6.0 • независимая версия",13,0xffa1a1a1);
        heading("Установщик APK");
        button("Открыть установщик APK",()->startActivity(new Intent(this,InstallerActivity.class)));
        heading("Подключение");status=label("",15,Color.WHITE);
        button("Обновить диагностику",this::refresh);
        button("Разрешить настройки через Shizuku",this::requestGrant);
        button("Скопировать команду ADB",()->{
            copy("ADB","adb shell pm grant com.infend.gctuneadb android.permission.WRITE_SECURE_SETTINGS");
            show("Команда скопирована. Выполни через доверенный ADB-клиент.");
        });
        heading("Кастомизация и обновления");
        button("Шрифты TTF / OTF и темы ITZ",()->startActivity(new Intent(this,CustomizationActivity.class)));
        button("Модули настроек",()->startActivity(new Intent(this,ModuleActivity.class)));
        button("Импорт и экспорт профилей",()->startActivity(new Intent(this,ProfileActivity.class)));
        button("Проверить обновления",()->startActivity(new Intent(this,UpdateActivity.class)));
        heading("Инструменты");
        button("Редактор настроек Android",()->startActivity(new Intent(this,SettingsEditorActivity.class)));
        button("Менеджер приложений",()->startActivity(new Intent(this,AppManagerActivity.class)));
        button("Ультраигровой режим Vivo",()->{
            try{startActivity(new Intent("com.vivo.gamecube.MAIN").setPackage("com.vivo.gamecube"));}
            catch(Exception e){try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:com.vivo.gamecube")));}catch(Exception ex){show("Game Cube недоступен.");}}
        });
        heading("Анимации Android");scales=label("",15,Color.WHITE);
        button("Масштаб 0,5×",()->changeScales("0.5"));
        button("Масштаб 1×",()->changeScales("1.0"));
        button("Отключить анимации",()->changeScales("0.0"));
        button("Вернуть исходные значения",this::restoreScales);
        heading("Экран и текст");display=label("",15,Color.WHITE);
        button("Разрешить изменение системных настроек",this::openWriteSettings);
        button("Масштаб текста",()->chooseSetting(DISPLAY_KEYS[0],"Масштаб текста",new String[]{"0,85×","1×","1,15×","1,3×"},new String[]{"0.85","1.0","1.15","1.3"}));
        button("Время отключения экрана",()->chooseSetting(DISPLAY_KEYS[1],"Время отключения экрана",new String[]{"15 секунд","30 секунд","1 минута","2 минуты","5 минут"},new String[]{"15000","30000","60000","120000","300000"}));
        button("Автоповорот экрана",()->chooseSetting(DISPLAY_KEYS[2],"Автоповорот экрана",new String[]{"Выключить","Включить"},new String[]{"0","1"}));
        button("Автоматическая яркость",()->chooseSetting(DISPLAY_KEYS[3],"Автоматическая яркость",new String[]{"Ручная","Автоматическая"},new String[]{"0","1"}));
        button("Восстановить параметры экрана",this::restoreDisplay);
        heading("Системные параметры");
        button("Экран и яркость",()->open(Settings.ACTION_DISPLAY_SETTINGS));
        button("Специальные возможности",()->open(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        button("Настройки разработчика",()->open(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
        button("Настройки приложений по умолчанию",()->open(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS));
        button("Скопировать диагностический отчёт",this::copyReport);
        heading("Результат");result=label("Изменения применяются только после нажатия кнопки.",14,ACCENT);result.setTextIsSelectable(true);
        heading("Ограничения");label("UID 1000 не используется. Шрифты Vivo, темы ITZ, системные оверлеи и оригинальные модули GC-Tune не перенесены.",14,0xffaaaaaa);
        args=new Shizuku.UserServiceArgs(new ComponentName(this,GrantService.class)).daemon(false).processNameSuffix("settings_grant").version(2);
        Shizuku.addRequestPermissionResultListener(permissionListener);
        Shizuku.addBinderReceivedListenerSticky(received);
        Shizuku.addBinderDeadListener(dead);
        refresh();
        CustomizationActivity.applySavedFont(this,content);
    }
    @Override protected void onResume(){super.onResume();if(status!=null){refresh();CustomizationActivity.applySavedFont(this,content);}}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView label(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setPadding(0,dp(5),0,dp(5));content.addView(t);return t;}
    private void heading(String s){TextView t=label(s,17,ACCENT);t.setPadding(0,dp(19),0,dp(6));}
    private void button(String s,Runnable r){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(Color.WHITE);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff252525));b.setOnClickListener(v->r.run());content.addView(b,new LinearLayout.LayoutParams(-1,-2));}
    private void copy(String title,String text){((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText(title,text));}
    private boolean hasPermission(){return checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS)==PackageManager.PERMISSION_GRANTED;}
    private void refresh(){
        if(closed||status==null)return;
        String game;try{game=getPackageManager().getPackageInfo("com.vivo.gamecube",0).versionName;}catch(Exception e){game="не обнаружен";}
        String sh="не запущен";
        try{if(Shizuku.pingBinder()){sh="подключён";if(Shizuku.checkSelfPermission()==PackageManager.PERMISSION_GRANTED)sh+=" · UID "+Shizuku.getUid();else sh+=" · нет разрешения";}}catch(RuntimeException e){sh="ошибка подключения";}
        status.setText(Build.MANUFACTURER+" "+Build.MODEL+"\nAndroid "+Build.VERSION.RELEASE+" / API "+Build.VERSION.SDK_INT+"\nGame Cube: "+game+"\nShizuku: "+sh+"\nWRITE_SECURE_SETTINGS: "+(hasPermission()?"выдано":"нет"));
        try{display.setText("WRITE_SETTINGS: "+(Settings.System.canWrite(this)?"выдано":"нет")+"\nМасштаб текста: "+readDisplay(DISPLAY_KEYS[0])+"\nТайм-аут (мс): "+readDisplay(DISPLAY_KEYS[1])+"\nАвтоповорот: "+readDisplay(DISPLAY_KEYS[2])+"\nРежим яркости: "+readDisplay(DISPLAY_KEYS[3]));}catch(Exception e){display.setText("Чтение недоступно: "+e.getMessage());}
        try{scales.setText("Окна: "+read(KEYS[0])+"\nПереходы: "+read(KEYS[1])+"\nАниматор: "+read(KEYS[2]));}catch(Exception e){scales.setText("Чтение недоступно: "+e.getMessage());}
    }
    private void requestGrant(){
        if(pending){show("Запрос уже выполняется.");return;}
        if(hasPermission()){show("Разрешение уже выдано.");return;}
        new AlertDialog.Builder(this).setTitle("Разрешение Android").setMessage("Выдать WRITE_SECURE_SETTINGS только этому приложению через авторизованный Shizuku ADB? Можно отозвать через ADB.").setNegativeButton("Отмена",null).setPositiveButton("Разрешить",(d,w)->beginGrant()).show();
    }
    private void beginGrant(){
        try{
            if(!Shizuku.pingBinder()||Shizuku.isPreV11()){show("Запусти актуальный Shizuku через беспроводную отладку.");return;}
            pending=true;int id=++attempt;show("Запрос разрешения…");
            ui.postDelayed(()->{if(pending&&id==attempt)finishGrant("Время ожидания истекло. Проверь Shizuku.");},30000);
            if(Shizuku.checkSelfPermission()==PackageManager.PERMISSION_GRANTED)connect();
            else if(Shizuku.shouldShowRequestPermissionRationale())finishGrant("Разреши приложение в Shizuku вручную.");
            else Shizuku.requestPermission(REQUEST);
        }catch(Exception e){finishGrant("Ошибка: "+e);}
    }
    private void connect(){
        if(!pending||closed||binding)return;
        try{if(Shizuku.getUid()!=2000){finishGrant("Поддерживается только режим ADB (UID 2000).");return;}binding=true;Shizuku.bindUserService(args,connection);}
        catch(Exception e){finishGrant("Ошибка запуска: "+e);}
    }
    private void finishGrant(String msg){
        pending=false;attempt++;
        if(binding){binding=false;try{Shizuku.unbindUserService(args,connection,true);}catch(Exception ignored){}}
        if(!closed){refresh();show(msg+"\nПроверка разрешения: "+(hasPermission()?"выдано":"нет"));}
    }
    private String read(String k){return Settings.Global.getString(getContentResolver(),k);}
    private String readDisplay(String k){return Settings.System.getString(getContentResolver(),k);}
    private final SettingTransaction.Store globalStore=new SettingTransaction.Store(){
        public String read(String k){return MainActivity.this.read(k);}
        public boolean write(String k,String v){return Settings.Global.putString(getContentResolver(),k,v);}
    };
    private final SettingTransaction.Store displayStore=new SettingTransaction.Store(){
        public String read(String k){return readDisplay(k);}
        public boolean write(String k,String v){return Settings.System.putString(getContentResolver(),k,v);}
    };
    private void changeScales(String v){
        if(!hasPermission()){show("Сначала выдай разрешение через ADB или Shizuku.");return;}
        new AlertDialog.Builder(this).setTitle("Изменить анимации?").setMessage("Исходные значения сохраняются для восстановления.").setNegativeButton("Отмена",null).setPositiveButton("Применить",(d,w)->applyScales(v,false)).show();
    }
    private void restoreScales(){
        if(!hasPermission()){show("Сначала выдай разрешение.");return;}
        if(!getPreferences(0).getBoolean("saved",false)){show("Резервной копии нет.");return;}
        new AlertDialog.Builder(this).setTitle("Восстановить анимации?").setNegativeButton("Отмена",null).setPositiveButton("Восстановить",(d,w)->applyScales(null,true)).show();
    }
    private String backupKey(String k){return "display."+k;}
    private void openWriteSettings(){
        try{startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,android.net.Uri.parse("package:"+getPackageName())));}catch(Exception e){show("Экран разрешения недоступен: "+e.getMessage());}
    }
    private void copyReport(){refresh();copy("Диагностика","GC-Tune ADB Edition 0.6.0\n"+status.getText()+"\n"+scales.getText()+"\n"+display.getText()+"\nПоследняя операция: "+result.getText());show("Отчёт скопирован. IMEI, серийный номер и аккаунты не включены.");}
    private void chooseSetting(String k,String title,String[] labels,String[] values){
        if(!Settings.System.canWrite(this)){show("Сначала разреши изменение системных настроек.");return;}
        new AlertDialog.Builder(this).setTitle(title).setItems(labels,(d,i)->new AlertDialog.Builder(this).setTitle("Применить: "+labels[i]+"?").setMessage("Исходное значение сохраняется до восстановления.").setNegativeButton("Отмена",null).setPositiveButton("Применить",(a,b)->applyDisplay(k,values[i])).show()).setNegativeButton("Отмена",null).show();
    }
    private void applyDisplay(String k,String v){
        if(ProfileActivity.active(this)){show("Сначала восстанови активный профиль настроек.");return;}
        if(!Settings.System.canWrite(this)){show("Разрешение WRITE_SETTINGS не выдано.");return;}
        SharedPreferences p=getPreferences(0);
        try{
            if(!p.contains(backupKey(k))){String before=readDisplay(k);if(!p.edit().putString(backupKey(k),before==null?"__NULL__":before).commit())throw new IllegalStateException("Не удалось сохранить резервную копию");}
            SettingTransaction.apply(displayStore,new String[]{k},new String[]{v});show("Запись подтверждена. Эффект зависит от прошивки.");
        }catch(Exception e){showError(e);}refresh();
    }
    private void restoreDisplay(){
        if(ProfileActivity.active(this)){show("Сначала восстанови активный профиль настроек.");return;}
        if(!Settings.System.canWrite(this)){show("Разрешение WRITE_SETTINGS не выдано.");return;}
        SharedPreferences p=getPreferences(0);
        java.util.ArrayList<String> keys=new java.util.ArrayList<>(),values=new java.util.ArrayList<>();
        for(String k:DISPLAY_KEYS)if(p.contains(backupKey(k))){keys.add(k);String v=p.getString(backupKey(k),"__NULL__");values.add("__NULL__".equals(v)?null:v);}
        if(keys.isEmpty()){show("Резервной копии параметров экрана нет.");return;}
        new AlertDialog.Builder(this).setTitle("Восстановить параметры экрана?").setNegativeButton("Отмена",null).setPositiveButton("Восстановить",(d,w)->{
            try{SettingTransaction.apply(displayStore,keys.toArray(new String[0]),values.toArray(new String[0]));SharedPreferences.Editor ed=p.edit();for(String k:keys)ed.remove(backupKey(k));show(ed.commit()?"Исходные параметры экрана восстановлены.":"Параметры восстановлены, но копия не очищена.");}catch(Exception e){showError(e);}refresh();
        }).show();
    }
    private void applyScales(String v,boolean restore){
        if(ProfileActivity.active(this)){show("Сначала восстанови активный профиль настроек.");return;}
        SharedPreferences p=getPreferences(0);
        try{
            if(!restore&&!p.getBoolean("saved",false)){SharedPreferences.Editor ed=p.edit().putBoolean("saved",true);for(String k:KEYS){String before=read(k);ed.putString(k,before==null?"__NULL__":before);}if(!ed.commit())throw new IllegalStateException("Не удалось сохранить исходные значения");}
            String[] desired=new String[KEYS.length];
            for(int i=0;i<KEYS.length;i++){String value=restore?p.getString(KEYS[i],"__NULL__"):v;desired[i]="__NULL__".equals(value)?null:value;}
            SettingTransaction.apply(globalStore,KEYS,desired);
            if(restore){SharedPreferences.Editor ed=p.edit().remove("saved");for(String k:KEYS)ed.remove(k);show(ed.commit()?"Исходные параметры восстановлены.":"Параметры восстановлены, но копия не очищена.");}
            else show("Запись подтверждена чтением трёх параметров.");
        }catch(Exception e){showError(e);}refresh();
    }
    private void showError(Exception e){String rollback=e instanceof SettingTransaction.Failure?(((SettingTransaction.Failure)e).rollbackConfirmed?"\nОткат подтверждён.":"\nОткат не подтверждён. Проверь параметры вручную."):"";show("Ошибка: "+e.getMessage()+rollback);}
    private void open(String action){try{startActivity(new Intent(action));}catch(Exception e){show("Экран недоступен на этой прошивке.");}}
    private void show(String s){if(!closed&&result!=null)result.setText(s);}
    @Override protected void onDestroy(){closed=true;pending=false;ui.removeCallbacksAndMessages(null);Shizuku.removeRequestPermissionResultListener(permissionListener);Shizuku.removeBinderReceivedListener(received);Shizuku.removeBinderDeadListener(dead);if(binding)try{Shizuku.unbindUserService(args,connection,true);}catch(Exception ignored){}worker.shutdownNow();super.onDestroy();}
}
