package com.infend.gctuneadb;
import java.util.Objects;
final class SettingTransaction {
    interface Store { String read(String key) throws Exception; boolean write(String key,String value) throws Exception; }
    static boolean same(String a,String b) {
        if(Objects.equals(a,b))return true;
        if(a==null||b==null)return false;
        try{return Double.compare(Double.parseDouble(a),Double.parseDouble(b))==0;}catch(NumberFormatException e){return false;}
    }
    static final class Failure extends Exception {
        final boolean rollbackConfirmed;
        Failure(Exception cause,boolean rollbackConfirmed){super(cause.getMessage(),cause);this.rollbackConfirmed=rollbackConfirmed;}
    }
    static void apply(Store store,String[] keys,String[] values)throws Exception{
        if(keys.length!=values.length)throw new IllegalArgumentException("Несовпадение параметров");
        String[] before=new String[keys.length];
        for(int i=0;i<keys.length;i++)before[i]=store.read(keys[i]);
        int attempted=0;
        try{
            for(int i=0;i<keys.length;i++){
                attempted=i+1;
                if(!store.write(keys[i],values[i])||!same(values[i],store.read(keys[i])))throw new IllegalStateException("Запись не подтверждена: "+keys[i]);
            }
        }catch(Exception e){
            boolean restored=true;
            for(int i=attempted-1;i>=0;i--)try{
                if(!same(before[i],store.read(keys[i])))restored &= store.write(keys[i],before[i])&&same(before[i],store.read(keys[i]));
            }catch(Exception ex){restored=false;}
            throw new Failure(e,restored);
        }
    }
}
