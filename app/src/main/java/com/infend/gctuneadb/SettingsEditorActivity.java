package com.infend.gctuneadb;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.provider.Settings;
import android.net.Uri;
import android.widget.*;
import android.text.*;
import android.view.*;
import java.util.Locale;

public final class SettingsEditorActivity extends Activity {
    private LinearLayout list;
    private EditText search;
    private TextView result;
    private String table="all";
    private static final int ACCENT=0xff80cbc4;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.BLACK);getWindow().setNavigationBarColor(Color.BLACK);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(Color.BLACK);
        scroll.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(16),dp(12),dp(16),dp(24));scroll.addView(box);setContentView(scroll);
        button(box,"‹ Назад",this::finish);label(box,"Редактор настроек",25,Color.WHITE);
        label(box,"System / Global / Secure · штатные API",14,0xffaaaaaa);
        label(box,"Только проверяемые параметры. Исходное значение сохраняется перед изменением. Secure доступен для чтения.",14,0xffaaaaaa);
        search=new EditText(this);search.setSingleLine(true);search.setHint("Поиск параметра");box.addView(search);
        Spinner filter=new Spinner(this);String[] labels={"Все","System","Global","Secure"};
        ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,labels);filter.setAdapter(adapter);box.addView(filter);
        button(box,"Разрешить изменение системных настроек",()->{try{startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,Uri.parse("package:"+getPackageName())));}catch(Exception e){show("Разрешение недоступно: "+e.getMessage());}});
        result=label(box,"Готов",14,ACCENT);result.setTextIsSelectable(true);
        list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);box.addView(list);
        filter.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> p,View v,int pos,long id){table=new String[]{"all","system","global","secure"}[pos];render();}
            public void onNothingSelected(AdapterView<?> p){}
        });
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int b,int c){render();}public void afterTextChanged(Editable e){}});
        render();
    }
    @Override protected void onResume(){super.onResume();if(list!=null)render();}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView label(LinearLayout box,String text,int size,int color){TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(color);t.setPadding(0,dp(6),0,dp(6));box.addView(t);return t;}
    private void button(LinearLayout box,String text,Runnable r){Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setOnClickListener(v->r.run());box.addView(b);}
    private SharedPreferences backup(){return getSharedPreferences("editor_backups",0);}
    private String read(SettingsCatalog.Item i){
        if(i.table.equals("system"))return Settings.System.getString(getContentResolver(),i.key);
        if(i.table.equals("global"))return Settings.Global.getString(getContentResolver(),i.key);
        return Settings.Secure.getString(getContentResolver(),i.key);
    }
    private boolean write(SettingsCatalog.Item i,String value){
        if(!i.writable)return false;
        if(i.table.equals("system"))return Settings.System.putString(getContentResolver(),i.key,value);
        if(i.table.equals("global"))return Settings.Global.putString(getContentResolver(),i.key,value);
        return false;
    }
    private boolean permitted(SettingsCatalog.Item i){
        return i.writable&&(i.table.equals("system")?Settings.System.canWrite(this):checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS)==PackageManager.PERMISSION_GRANTED);
    }
    private void render(){
        if(list==null)return;list.removeAllViews();String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);int count=0;
        for(SettingsCatalog.Item i:SettingsCatalog.ITEMS){
            if(!table.equals("all")&&!table.equals(i.table))continue;
            if(!(i.title+" "+i.id()).toLowerCase(Locale.ROOT).contains(q))continue;count++;
            label(list,i.title,17,Color.WHITE);
            String value;try{value=read(i);}catch(Exception e){value="недоступно";}
            label(list,i.id()+" · "+(value==null?"не задано":value),13,0xffaaaaaa);
            if(i.writable){button(list,"Изменить",()->edit(i));if(backup().contains(i.id()))button(list,"Восстановить исходное",()->restore(i));}
        }
        if(count==0)label(list,"Ничего не найдено",15,0xffaaaaaa);
    }
    private void edit(SettingsCatalog.Item i){
        if(!permitted(i)){show("Нет разрешения для "+i.table+". Выдай его в настройках приложения.");return;}
        EditText field=new EditText(this);field.setSingleLine(true);
        field.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|(i.integer?0:android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL));
        try{String v=read(i);field.setText(v==null?"":v);}catch(Exception e){show("Чтение недоступно");return;}
        AlertDialog d=new AlertDialog.Builder(this).setTitle(i.title).setMessage("Допустимо: "+i.min+" – "+i.max).setView(field).setNegativeButton("Отмена",null).setPositiveButton("Применить",null).create();
        d.setOnShowListener(x->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{String value=field.getText().toString().trim();if(!i.valid(value)){field.setError("Недопустимое значение");return;}d.dismiss();apply(i,value,false);}));
        d.show();
    }
    private void restore(SettingsCatalog.Item i){
        if(!permitted(i)){show("Нет разрешения");return;}
        new AlertDialog.Builder(this).setTitle("Восстановить "+i.title+"?").setNegativeButton("Отмена",null).setPositiveButton("Восстановить",(d,w)->{
            String v=backup().getString(i.id(),"__NULL__");apply(i,"__NULL__".equals(v)?null:v,true);
        }).show();
    }
    private void apply(SettingsCatalog.Item i,String value,boolean restore){
        if(ProfileActivity.active(this)){show("Сначала восстанови активный профиль настроек.");return;}
        if(!permitted(i)){show("Нет разрешения");return;}
        try{
            if(!restore&&!backup().contains(i.id())){String original=read(i);if(!backup().edit().putString(i.id(),original==null?"__NULL__":original).commit())throw new IllegalStateException("Не удалось сохранить копию");}
            SettingTransaction.apply(new SettingTransaction.Store(){
                public String read(String k){return SettingsEditorActivity.this.read(i);}
                public boolean write(String k,String v){return SettingsEditorActivity.this.write(i,v);}
            },new String[]{i.key},new String[]{value});
            if(restore){show(backup().edit().remove(i.id()).commit()?"Исходное значение восстановлено":"Значение восстановлено; копия сохранена");}
            else show("Запись подтверждена. Эффект зависит от прошивки.");
        }catch(SettingTransaction.Failure e){show("Ошибка: "+e.getMessage()+(e.rollbackConfirmed?" · откат подтверждён":" · откат не подтверждён"));}
        catch(Exception e){show("Ошибка: "+e.getMessage());}
        render();
    }
    private void show(String s){result.setText(s);}
}
