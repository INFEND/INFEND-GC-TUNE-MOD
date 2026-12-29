package com.infend.gctuneadb;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.os.Bundle;
import android.net.Uri;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import android.text.*;
import java.util.*;

public final class AppManagerActivity extends Activity {
    private static final class Entry {
        String name,pkg,version;boolean system;
        Entry(String n,String p,String v,boolean s){name=n;pkg=p;version=v;system=s;}
    }
    private final ArrayList<Entry> entries=new ArrayList<>();
    private LinearLayout list;
    private TextView count;
    private EditText query;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.BLACK);getWindow().setNavigationBarColor(Color.BLACK);
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setBackgroundColor(Color.BLACK);box.setPadding(dp(16),dp(10),dp(16),dp(10));setContentView(box);
        box.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(dp(16)+i.getSystemWindowInsetLeft(),dp(10)+i.getSystemWindowInsetTop(),dp(16)+i.getSystemWindowInsetRight(),dp(10)+i.getSystemWindowInsetBottom());return i;});
        button(box,"‹ Назад",this::finish);label(box,"Менеджер приложений",25,Color.WHITE);
        query=new EditText(this);query.setSingleLine(true);query.setHint("Название или пакет");box.addView(query);
        button(box,"Обновить",this::load);
        count=label(box,"",14,0xff80cbc4);
        ScrollView scroll=new ScrollView(this);list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);scroll.addView(list);box.addView(scroll,new LinearLayout.LayoutParams(-1,0,1f));
        query.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int b,int c){render();}public void afterTextChanged(Editable e){}});
        load();
    }
    @Override protected void onResume(){super.onResume();if(list!=null)load();}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView label(LinearLayout box,String text,int size,int color){TextView t=new TextView(this);t.setText(text);t.setTextColor(color);t.setTextSize(size);t.setPadding(0,dp(5),0,dp(5));box.addView(t);return t;}
    private void button(LinearLayout box,String title,Runnable action){Button b=new Button(this);b.setAllCaps(false);b.setText(title);b.setOnClickListener(v->action.run());box.addView(b);}
    private void load(){
        entries.clear();PackageManager pm=getPackageManager();HashSet<String> seen=new HashSet<>();
        try{
            for(ResolveInfo r:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)){
                if(r.activityInfo==null||!seen.add(r.activityInfo.packageName))continue;
                String p=r.activityInfo.packageName;ApplicationInfo app=r.activityInfo.applicationInfo;
                String version="—";try{version=pm.getPackageInfo(p,0).versionName;}catch(Exception ignored){}
                entries.add(new Entry(app.loadLabel(pm).toString(),p,version,(app.flags&ApplicationInfo.FLAG_SYSTEM)!=0));
            }
        }catch(Exception e){Toast.makeText(this,"Ошибка списка: "+e.getMessage(),Toast.LENGTH_LONG).show();}
        entries.sort(Comparator.comparing(e->e.name.toLowerCase(Locale.ROOT)));render();
    }
    private void render(){
        if(list==null)return;list.removeAllViews();String q=query.getText().toString().trim().toLowerCase(Locale.ROOT);int n=0;
        for(Entry e:entries){
            if(!(e.name+" "+e.pkg).toLowerCase(Locale.ROOT).contains(q))continue;n++;
            TextView t=label(list,e.name,17,Color.WHITE);label(list,e.pkg+" · "+e.version+(e.system?" · системное":""),13,0xffaaaaaa);
            t.setOnClickListener(v->details(e));button(list,"Управление",()->details(e));
        }
        count.setText("Найдено: "+n+" / "+entries.size()+" · приложения с иконкой запуска");
    }
    private void details(Entry e){
        new AlertDialog.Builder(this).setTitle(e.name).setMessage(e.pkg+"\nВерсия: "+e.version+(e.system?"\nСистемное приложение":""))
            .setItems(new String[]{"Открыть","Системная карточка (разрешения, память, удаление)","Скопировать пакет"},(d,w)->{
                try{
                    if(w==0){Intent i=getPackageManager().getLaunchIntentForPackage(e.pkg);if(i==null)throw new IllegalStateException("Запуск недоступен");startActivity(i);}
                    else if(w==1)startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+e.pkg)));
                    else {((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Пакет",e.pkg));Toast.makeText(this,"Скопировано",Toast.LENGTH_SHORT).show();}
                }catch(Exception ex){Toast.makeText(this,ex.getMessage(),Toast.LENGTH_LONG).show();}
            }).setNegativeButton("Закрыть",null).show();
    }
}
