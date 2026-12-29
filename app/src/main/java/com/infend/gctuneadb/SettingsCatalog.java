package com.infend.gctuneadb;
import java.util.Arrays;
import java.util.List;
final class SettingsCatalog {
    static final class Item {
        final String table,key,title; final double min,max; final boolean integer,writable;
        Item(String table,String key,String title,double min,double max,boolean integer,boolean writable){
            this.table=table;this.key=key;this.title=title;this.min=min;this.max=max;this.integer=integer;this.writable=writable;
        }
        String id(){return table+"."+key;}
        boolean valid(String value){
            if(!writable||value==null||value.length()>24)return false;
            try{
                if(integer&&!value.matches("[0-9]+"))return false;
                if(!integer&&!value.matches("[0-9]+(\\.[0-9]+)?"))return false;
                double n=Double.parseDouble(value);return Double.isFinite(n)&&n>=min&&n<=max&&(!integer||Math.rint(n)==n);
            }catch(NumberFormatException e){return false;}
        }
    }
    private static Item i(String t,String k,String l,double a,double b,boolean n){return new Item(t,k,l,a,b,n,true);}
    static final List<Item> ITEMS=Arrays.asList(
        i("global","window_animation_scale","Анимация окон",0,3,false),
        i("global","transition_animation_scale","Анимация переходов",0,3,false),
        i("global","animator_duration_scale","Длительность анимаций",0,3,false),
        i("system","font_scale","Масштаб текста",0.85,1.5,false),
        i("system","screen_off_timeout","Тайм-аут экрана (мс)",15000,600000,true),
        i("system","accelerometer_rotation","Автоповорот",0,1,true),
        i("system","screen_brightness_mode","Автояркость",0,1,true),
        i("system","haptic_feedback_enabled","Тактильный отклик",0,1,true),
        i("system","sound_effects_enabled","Звуки интерфейса",0,1,true),
        i("system","dtmf_tone","Звук набора номера",0,1,true),
        new Item("secure","ui_night_mode","Режим темы (чтение)",0,0,true,false),
        new Item("secure","accessibility_enabled","Специальные возможности (чтение)",0,0,true,false)
    );
}
