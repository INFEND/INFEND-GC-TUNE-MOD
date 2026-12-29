package com.infend.gctuneadb;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.json.*;

public final class ProfileActivity extends Activity {
    private static final int IMPORT=101,EXPORT=102;
    private static final int MAX=64*1024;
    private TextView result;
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("profile_transaction",0);}
    static boolean active(Context c){return prefs(c).contains("backup");}
    private static final class Change {
        final SettingsCatalog.Item item;final String value;
        Change(SettingsCatalog.Item i,String v){item=i;value=v;}
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(Color.BLACK);
        scroll.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(24,24,24,24);scroll.addView(box);setContentView(scroll);
        button(box,"‹ Назад",this::finish);label(box,"Профили настроек",25);
        label(box,"Импорт JSON-модулей без скриптов. Разрешены только параметры встроенного каталога. Исходные значения сохраняются до восстановления.",15);
        button(box,"Импортировать профиль",()->pick(false));
        button(box,"Экспортировать текущие настройки",()->pick(true));
        button(box,"Восстановить до применения профиля",this::restore);
        button(box,"Формат JSON: скопировать пример",()->{
            ((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("JSON","{\"format\":1,\"name\":\"Быстрые анимации\",\"settings\":[{\"table\":\"global\",\"key\":\"window_animation_scale\",\"value\":\"0.5\"}]}"));
            show("Пример скопирован");
        });
        result=label(box,active(this)?"Активен профиль. Перед другим изменением восстанови исходные значения.":"Нет активного профиля",15);result.setTextIsSelectable(true);
    }
    private TextView label(LinearLayout b,String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextColor(Color.WHITE);t.setTextSize(size);t.setPadding(0,12,0,12);b.addView(t);return t;}
    private void button(LinearLayout b,String s,Runnable r){Button v=new Button(this);v.setText(s);v.setAllCaps(false);v.setOnClickListener(w->r.run());b.addView(v);}
    private void pick(boolean export){
        Intent i=new Intent(export?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT).setType(export?"application/json":"*/*").addCategory(Intent.CATEGORY_OPENABLE);
        if(export)i.putExtra(Intent.EXTRA_TITLE,"gctune-profile.json");
        try{startActivityForResult(i,export?EXPORT:IMPORT);}catch(Exception e){show("Проводник недоступен");}
    }
    @Override protected void onActivityResult(int request,int code,Intent data){
        super.onActivityResult(request,code,data);if(code!=RESULT_OK||data==null||data.getData()==null)return;
        try{if(request==IMPORT)load(data.getData());else if(request==EXPORT)export(data.getData());}catch(Exception e){show("Ошибка: "+e.getMessage());}
    }
    private String read(SettingsCatalog.Item i){
        return i.table.equals("system")?Settings.System.getString(getContentResolver(),i.key):Settings.Global.getString(getContentResolver(),i.key);
    }
    private boolean write(SettingsCatalog.Item i,String value){
        if(!i.writable)return false;
        return i.table.equals("system")?Settings.System.putString(getContentResolver(),i.key,value):Settings.Global.putString(getContentResolver(),i.key,value);
    }
    private boolean permitted(SettingsCatalog.Item i){
        return i.writable&&(i.table.equals("system")?Settings.System.canWrite(this):checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS)==PackageManager.PERMISSION_GRANTED);
    }
    private SettingsCatalog.Item item(String table,String key)throws IOException{
        for(SettingsCatalog.Item i:SettingsCatalog.ITEMS)if(i.writable&&i.table.equals(table)&&i.key.equals(key))return i;
        throw new IOException("Параметр не поддерживается: "+table+"."+key);
    }
    private ArrayList<Change> parse(JSONArray a,boolean backup)throws Exception{
        if(a.length()==0||a.length()>SettingsCatalog.ITEMS.size())throw new IOException("Неверное число параметров");
        ArrayList<Change> list=new ArrayList<>();HashSet<String> seen=new HashSet<>();
        for(int n=0;n<a.length();n++){
            JSONObject o=a.getJSONObject(n);SettingsCatalog.Item i=item(o.getString("table"),o.getString("key"));
            if(!seen.add(i.id()))throw new IOException("Дублирующий параметр: "+i.id());
            if(!o.has("value"))throw new IOException("Нет значения");
            String v=o.isNull("value")?null:o.getString("value");
            if(!backup&&!i.valid(v))throw new IOException("Недопустимое значение: "+i.id());
            list.add(new Change(i,v));
        }
        return list;
    }
    private JSONObject entry(SettingsCatalog.Item i,String value)throws JSONException{
        return new JSONObject().put("table",i.table).put("key",i.key).put("value",value==null?JSONObject.NULL:value);
    }
    private boolean oldBackups(){
        SharedPreferences main=getSharedPreferences("MainActivity",0);
        if(main.getBoolean("saved",false)||getSharedPreferences("module_backup",0).getBoolean("saved",false)||!getSharedPreferences("editor_backups",0).getAll().isEmpty())return true;
        for(String k:main.getAll().keySet())if(k.startsWith("display."))return true;
        return false;
    }
    private void load(Uri uri)throws Exception{
        if(active(this)||oldBackups()){show("Сначала восстанови активный профиль и резервные копии редактора или пресетов.");return;}
        String json;
        try(InputStream in=getContentResolver().openInputStream(uri);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            if(in==null)throw new IOException("Файл недоступен");byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()+n>MAX)throw new IOException("Профиль больше 64 КБ");out.write(b,0,n);}json=out.toString("UTF-8");
        }
        JSONObject profile=new JSONObject(json);if(profile.getInt("format")!=1)throw new IOException("Неподдерживаемый формат");
        ArrayList<Change> list=parse(profile.getJSONArray("settings"),false);
        String name=profile.optString("name","Профиль");if(name.length()>100)name=name.substring(0,100);
        StringBuilder text=new StringBuilder(name).append("\n\n");
        for(Change c:list){if(!permitted(c.item))throw new IOException("Нет разрешения для "+c.item.table);text.append(c.item.title).append(": ").append(read(c.item)).append(" → ").append(c.value).append("\n");}
        new AlertDialog.Builder(this).setTitle("Применить профиль?").setMessage(text.toString()).setNegativeButton("Отмена",null).setPositiveButton("Применить",(d,w)->apply(list,false)).show();
    }
    private void export(Uri uri)throws Exception{
        JSONArray a=new JSONArray();
        for(SettingsCatalog.Item i:SettingsCatalog.ITEMS)if(i.writable){try{String v=read(i);if(i.valid(v))a.put(entry(i,v));}catch(Exception ignored){}}
        if(a.length()==0)throw new IOException("Нет доступных параметров");
        byte[] bytes=new JSONObject().put("format",1).put("name","Экспорт GC-Tune").put("settings",a).toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new IOException("Файл недоступен");out.write(bytes);}
        show("Экспортировано параметров: "+a.length());
    }
    private void restore(){
        if(!active(this)){show("Нет активного профиля");return;}
        try{
            ArrayList<Change> list=parse(new JSONArray(prefs(this).getString("backup","[]")),true);
            new AlertDialog.Builder(this).setTitle("Восстановить исходные настройки?").setMessage("Параметров: "+list.size()).setNegativeButton("Отмена",null).setPositiveButton("Восстановить",(d,w)->apply(list,true)).show();
        }catch(Exception e){show("Ошибка копии: "+e.getMessage());}
    }
    private void apply(ArrayList<Change> list,boolean restore){
        try{
            if(!restore&&(active(this)||oldBackups()))throw new IOException("Сначала восстанови предыдущие изменения");
            String[] keys=new String[list.size()],values=new String[list.size()];HashMap<String,SettingsCatalog.Item> items=new HashMap<>();
            JSONArray before=new JSONArray();
            for(int n=0;n<list.size();n++){
                Change c=list.get(n);if(!permitted(c.item))throw new IOException("Нет разрешения для "+c.item.table);
                keys[n]=c.item.id();values[n]=c.value;items.put(keys[n],c.item);
                if(!restore)before.put(entry(c.item,read(c.item)));
            }
            if(!restore&&!prefs(this).edit().putString("backup",before.toString()).commit())throw new IOException("Не удалось сохранить резервную копию");
            SettingTransaction.apply(new SettingTransaction.Store(){
                public String read(String key){return ProfileActivity.this.read(items.get(key));}
                public boolean write(String key,String v){return ProfileActivity.this.write(items.get(key),v);}
            },keys,values);
            if(restore){show(prefs(this).edit().remove("backup").commit()?"Исходные значения восстановлены":"Восстановлено, копия сохранена");}
            else show("Профиль применён. Запись подтверждена, резервная копия сохранена.");
        }catch(SettingTransaction.Failure e){show("Ошибка: "+e.getMessage()+(e.rollbackConfirmed?" · откат подтверждён":" · откат не подтверждён")+". Копия сохранена.");}
        catch(Exception e){show("Ошибка: "+e.getMessage());}
    }
    private void show(String s){if(result!=null)result.setText(s);}
}
