package com.infend.gctuneadb;
import java.util.*;
public final class SettingTransactionTest {
    static class Fake implements SettingTransaction.Store {
        final Map<String,String> map=new HashMap<>();String fail;boolean corrupt,rollbackFail;
        public String read(String k){return map.get(k);}
        public boolean write(String k,String v){
            if(rollbackFail&&"a".equals(k)&&"1".equals(v))return false;
            if(k.equals(fail)&&"2".equals(v)){if(corrupt)map.put(k,"9");return false;}
            if(v==null)map.remove(k);else map.put(k,v);return true;
        }
    }
    static void check(boolean v){if(!v)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        Fake f=new Fake();f.map.put("a","1");
        SettingTransaction.apply(f,new String[]{"a","b"},new String[]{"2","2"});check("2".equals(f.read("a"))&&"2".equals(f.read("b")));
        SettingTransaction.apply(f,new String[]{"a","b"},new String[]{"1",null});check("1".equals(f.read("a"))&&f.read("b")==null);
        f.fail="b";f.corrupt=true;
        try{SettingTransaction.apply(f,new String[]{"a","b"},new String[]{"2","2"});throw new AssertionError();}catch(SettingTransaction.Failure e){check(e.rollbackConfirmed);}
        check("1".equals(f.read("a"))&&f.read("b")==null);
        f.rollbackFail=true;
        try{SettingTransaction.apply(f,new String[]{"a","b"},new String[]{"2","2"});throw new AssertionError();}catch(SettingTransaction.Failure e){check(!e.rollbackConfirmed);}
        check(SettingTransaction.same("1.0","1")&&!SettingTransaction.same(null,"0"));
        try{SettingTransaction.apply(f,new String[]{"a"},new String[]{});throw new AssertionError();}catch(IllegalArgumentException expected){}
        System.out.println("PASS: apply, null restore, partial write rollback, rollback failure reporting, numeric comparison, argument validation");
    }
}
