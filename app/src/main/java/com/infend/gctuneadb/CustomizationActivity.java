package com.infend.gctuneadb;
import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import java.util.concurrent.*;

public final class CustomizationActivity extends Activity {
    private static final int FONT=81,THEME=82;
    private static final long FONT_LIMIT=32L*1024*1024,THEME_LIMIT=128L*1024*1024;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private TextView sample,result;
    private File candidate;
    private Uri selectedFont,selectedTheme;
    private boolean closed;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(Color.BLACK);
        scroll.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(24,24,24,24);scroll.addView(box);setContentView(scroll);
        button(box,"‹ Назад",this::finish);
        label(box,"Кастомизация",25);
        label(box,"Шрифты TTF / OTF",20);
        sample=label(box,"Съешь ещё этих мягких французских булок.\nThe quick brown fox · 0123456789",23);
        applySavedFont(this,sample);
        button(box,"Выбрать шрифт",()->pick(FONT));
        button(box,"Применить на главном экране",this::saveFont);
        button(box,"Открыть TTF / OTF в штатных темах",()->openInThemes(selectedFont));
        button(box,"Настройки экрана и шрифта",()->{try{startActivity(new Intent(android.provider.Settings.ACTION_DISPLAY_SETTINGS));}catch(Exception e){show("Настройки недоступны");}});
        button(box,"Сбросить шрифт",()->{fontFile(this).delete();sample.setTypeface(Typeface.DEFAULT);if(candidate!=null)candidate.delete();candidate=null;selectedFont=null;show("Стандартный шрифт восстановлен");});
        label(box,"Темы ITZ",20);
        button(box,"Посмотреть содержимое ITZ",()->pick(THEME));
        button(box,"Открыть выбранный ITZ в штатных темах",()->openInThemes(selectedTheme));
        button(box,"Открыть штатные темы Vivo",()->{
            for(String p:new String[]{"com.bbk.theme","com.vivo.theme"})try{Intent i=getPackageManager().getLaunchIntentForPackage(p);if(i!=null){startActivity(i);return;}}catch(Exception ignored){}
            show("Штатное приложение тем не найдено или не имеет доступного экрана запуска.");
        });
        label(box,"Системное применение шрифта и ITZ не поддерживается без штатного разрешения Vivo. Импорт не изменяет системные файлы.",14);
        result=label(box,"Готов",14);result.setTextIsSelectable(true);
    }
    private TextView label(LinearLayout b,String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextColor(Color.WHITE);t.setTextSize(size);t.setPadding(0,12,0,12);b.addView(t);return t;}
    private void button(LinearLayout b,String s,Runnable r){Button v=new Button(this);v.setText(s);v.setAllCaps(false);v.setOnClickListener(w->r.run());b.addView(v);}
    private void pick(int request){try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),request);}catch(Exception e){show("Не удалось открыть проводник");}}
    private String name(Uri uri){try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())return c.getString(0);}catch(Exception ignored){}return "";}
    @Override protected void onActivityResult(int req,int code,Intent data){super.onActivityResult(req,code,data);
        if(code!=RESULT_OK||data==null||data.getData()==null||(req!=FONT&&req!=THEME))return;
        Uri uri=data.getData();String file=name(uri);String lower=file.toLowerCase(Locale.ROOT);
        if(req==FONT&&!lower.endsWith(".ttf")&&!lower.endsWith(".otf")||req==THEME&&!lower.endsWith(".itz")){show("Неверный формат файла");return;}
        if(req==FONT)selectedFont=null;else selectedTheme=null;
        show("Чтение: "+file);
        worker.execute(()->{
            File tmp=null;
            try(InputStream in=getContentResolver().openInputStream(uri)){
                if(in==null)throw new IOException("Файл недоступен");
                if(req==FONT){
                    tmp=File.createTempFile("font-",".tmp",getCacheDir());try(OutputStream out=new FileOutputStream(tmp)){copy(in,out,FONT_LIMIT);}
                    Typeface face=Typeface.createFromFile(tmp);File ready=tmp;tmp=null;
                    runOnUiThread(()->{if(closed){ready.delete();return;}if(candidate!=null)candidate.delete();candidate=ready;selectedFont=uri;sample.setTypeface(face);show("Шрифт загружен: "+file+" · "+ready.length()+" байт");});
                }else{
                    tmp=File.createTempFile("theme-",".itz",getCacheDir());try(OutputStream out=new FileOutputStream(tmp)){copy(in,out,THEME_LIMIT);}
                    StringBuilder list=new StringBuilder();int n=0;
                    try(ZipFile zip=new ZipFile(tmp)){Enumeration<? extends ZipEntry> entries=zip.entries();while(entries.hasMoreElements()){ZipEntry entry=entries.nextElement();if(++n>4096)throw new IOException("Слишком много записей");if(n<=60)list.append(entry.getName()).append(" · ").append(entry.getSize()).append(" B\n");}}
                    String message=file+"\nЗаписей: "+n+"\n"+list+(n>60?"…":"");runOnUiThread(()->{if(!closed){selectedTheme=uri;show(message);}});
                }
            }catch(Exception e){String message="Ошибка импорта: "+e.getMessage();runOnUiThread(()->show(message));}finally{if(tmp!=null)tmp.delete();}
        });
    }
    private void openInThemes(Uri uri){
        if(uri==null){show("Сначала выбери и проверь файл");return;}
        String type=getContentResolver().getType(uri);
        if(type==null)type="application/octet-stream";
        for(String p:new String[]{"com.bbk.theme","com.vivo.theme"}){
            Intent intent=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,type).setPackage(p)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            try{
                if(intent.resolveActivity(getPackageManager())!=null){
                    intent.setClipData(ClipData.newRawUri("Выбранный ресурс",uri));
                    startActivity(intent);show("Файл передан штатному приложению. Применение зависит от Vivo.");return;
                }
            }catch(Exception ignored){}
        }
        show("Vivo не предоставляет доступный обработчик этого файла. Автоматическое системное применение недоступно.");
    }
    private static void copy(InputStream in,OutputStream out,long limit)throws IOException{byte[] b=new byte[16384];long total=0;int n;while((n=in.read(b))!=-1){total+=n;if(total>limit)throw new IOException("Превышен лимит размера");out.write(b,0,n);}if(total==0)throw new IOException("Пустой файл");}
    private void saveFont(){
        if(candidate==null||!candidate.isFile()){show("Сначала выбери шрифт");return;}
        File tmp=new File(getFilesDir(),"font.new");
        try(InputStream in=new FileInputStream(candidate);OutputStream out=new FileOutputStream(tmp)){copy(in,out,FONT_LIMIT);}catch(Exception e){tmp.delete();show("Ошибка: "+e.getMessage());return;}
        try{java.nio.file.Files.move(tmp.toPath(),fontFile(this).toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING,java.nio.file.StandardCopyOption.ATOMIC_MOVE);show("Шрифт применится на главном экране");}catch(Exception e){tmp.delete();show("Не удалось сохранить: "+e.getMessage());}
    }
    private static File fontFile(Context c){return new File(c.getFilesDir(),"custom-font.ttf");}
    static void applySavedFont(Context c,View v){
        Typeface face=Typeface.DEFAULT;File f=fontFile(c);if(f.isFile())try{face=Typeface.createFromFile(f);}catch(RuntimeException ignored){}
        apply(v,face);
    }
    private static void apply(View v,Typeface t){if(v instanceof TextView)((TextView)v).setTypeface(t);if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)apply(g.getChildAt(i),t);}}
    private void show(String s){if(!closed&&result!=null)result.setText(s);}
    @Override protected void onDestroy(){closed=true;if(candidate!=null)candidate.delete();worker.shutdownNow();super.onDestroy();}
}
