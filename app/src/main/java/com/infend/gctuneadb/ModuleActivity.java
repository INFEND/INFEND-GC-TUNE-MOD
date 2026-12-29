package com.infend.gctuneadb;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;

public final class ModuleActivity extends Activity {
    private static final String[] KEYS={Settings.Global.WINDOW_ANIMATION_SCALE,Settings.Global.TRANSITION_ANIMATION_SCALE,Settings.Global.ANIMATOR_DURATION_SCALE};
    private TextView result;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(Color.BLACK);
        scroll.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(24,24,24,24);scroll.addView(box);setContentView(scroll);
        button(box,"‹ Назад",this::finish);label(box,"Модули",25);
        label(box,"Встроенные пресеты анимаций. Оригинальные скриптовые модули GC-Tune не выполняются. Не смешивай изменения с редактором до восстановления.",15);
        button(box,"Импорт / экспорт JSON-профилей",()->startActivity(new Intent(this,ProfileActivity.class)));
        button(box,"Быстрые анимации · 0,5×",()->confirm("0.5"));
        button(box,"Плавные анимации · 1,5×",()->confirm("1.5"));
        button(box,"Минимум анимаций · 0×",()->confirm("0"));
        button(box,"Восстановить исходные значения",()->confirm(null));
        result=label(box,"Готов",15);result.setTextIsSelectable(true);
    }
    private TextView label(LinearLayout b,String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(Color.WHITE);t.setPadding(0,12,0,12);b.addView(t);return t;}
    private void button(LinearLayout b,String s,Runnable r){Button v=new Button(this);v.setText(s);v.setAllCaps(false);v.setOnClickListener(w->r.run());b.addView(v);}
    private SharedPreferences backup(){return getSharedPreferences("module_backup",0);}
    private void confirm(String value){
        if(checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS)!=PackageManager.PERMISSION_GRANTED){result.setText("Выдай WRITE_SECURE_SETTINGS через главный экран.");return;}
        if(value==null&&!backup().getBoolean("saved",false)){result.setText("Нет резервной копии");return;}
        new AlertDialog.Builder(this).setTitle(value==null?"Восстановить настройки?":"Применить пресет "+value+"×?").setNegativeButton("Отмена",null).setPositiveButton("Подтвердить",(d,w)->apply(value)).show();
    }
    private void apply(String v){
        if(ProfileActivity.active(this)){result.setText("Сначала восстанови активный профиль настроек.");return;}
        SharedPreferences p=backup();
        try{
            if(v!=null&&!p.getBoolean("saved",false)){SharedPreferences.Editor e=p.edit().putBoolean("saved",true);for(String k:KEYS){String old=Settings.Global.getString(getContentResolver(),k);e.putString(k,old==null?"__NULL__":old);}if(!e.commit())throw new IllegalStateException("Ошибка резервного копирования");}
            String[] values=new String[KEYS.length];for(int i=0;i<KEYS.length;i++){String x=v==null?p.getString(KEYS[i],"__NULL__"):v;values[i]="__NULL__".equals(x)?null:x;}
            SettingTransaction.apply(new SettingTransaction.Store(){public String read(String k){return Settings.Global.getString(getContentResolver(),k);}public boolean write(String k,String val){return Settings.Global.putString(getContentResolver(),k,val);}},KEYS,values);
            if(v==null){boolean cleared=p.edit().clear().commit();result.setText(cleared?"Восстановлено":"Восстановлено, копия сохранена");}else result.setText("Пресет применён; запись проверена");
        }catch(SettingTransaction.Failure e){result.setText("Ошибка: "+e.getMessage()+(e.rollbackConfirmed?" · откат подтверждён":" · откат не подтверждён"));}
        catch(Exception e){result.setText("Ошибка: "+e.getMessage());}
    }
}
