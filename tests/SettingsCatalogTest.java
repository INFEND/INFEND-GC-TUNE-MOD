package com.infend.gctuneadb;
import java.util.*;
public final class SettingsCatalogTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        Set<String> seen=new HashSet<>();
        for(SettingsCatalog.Item item:SettingsCatalog.ITEMS){
            check(seen.add(item.id()));
            check(!item.valid(null)&&!item.valid("NaN")&&!item.valid("Infinity")&&!item.valid("1e3")&&!item.valid("-1"));
            if(item.writable){
                check(!item.table.equals("secure"));
                check(item.valid(item.integer?Long.toString((long)item.min):Double.toString(item.min)));
                check(!item.valid(Double.toString(item.max+1)));
            }else check(!item.valid("1"));
        }
        System.out.println("PASS: settings catalog, input validation, unique keys, read-only secure settings");
    }
}
