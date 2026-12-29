package com.infend.gctuneadb;
import android.os.ParcelFileDescriptor;
import android.os.Process;
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.*;

public final class ApkInstallService extends IApkInstallService.Stub {
    public ApkInstallService() {}
    @Override public String install(ParcelFileDescriptor[] files,long[] lengths,boolean testBuild,boolean grantRuntime) {
        int id=-1;
        try {
            if(Process.myUid()!=2000) throw new IOException("Требуется Shizuku ADB (UID 2000)");
            if(files==null||lengths==null||files.length==0||files.length>64||files.length!=lengths.length)throw new IOException("Неверный набор файлов");
            long size=0;
            for(int i=0;i<files.length;i++){if(files[i]==null||lengths[i]<=0||lengths[i]>4L*1024*1024*1024)throw new IOException("Неверный размер");size=Math.addExact(size,lengths[i]);}
            if(size>4L*1024*1024*1024)throw new IOException("Набор больше 4 ГиБ");
            ArrayList<String> create=new ArrayList<>(Arrays.asList("install-create","-r","-S",Long.toString(size)));
            if(testBuild)create.add("-t");if(grantRuntime)create.add("-g");
            String response=run(create,null,0);
            Matcher m=Pattern.compile("\\[(\\d+)\\]").matcher(response);
            if(!m.find())throw new IOException("Не получен ID сессии: "+response);
            id=Integer.parseInt(m.group(1));
            for(int i=0;i<files.length;i++){
                ParcelFileDescriptor fd=files[i];files[i]=null;
                try(InputStream in=new ParcelFileDescriptor.AutoCloseInputStream(fd)){
                    run(Arrays.asList("install-write","-S",Long.toString(lengths[i]),Integer.toString(id),"part"+i+".apk","-"),in,lengths[i]);
                }
            }
            String result=run(Arrays.asList("install-commit",Integer.toString(id)),null,0);
            id=-1;return "OK: "+result;
        } catch(Exception e){return "Ошибка установки: "+e.getMessage();}
        finally{
            if(id>=0)try{run(Arrays.asList("install-abandon",Integer.toString(id)),null,0);}catch(Exception ignored){}
            if(files!=null)for(ParcelFileDescriptor fd:files)if(fd!=null)try{fd.close();}catch(IOException ignored){}
        }
    }
    private String run(List<String> args,InputStream input,long length)throws Exception{
        ArrayList<String> cmd=new ArrayList<>();cmd.add("/system/bin/pm");cmd.addAll(args);
        java.lang.Process p=new ProcessBuilder(cmd).redirectErrorStream(true).start();
        ByteArrayOutputStream log=new ByteArrayOutputStream();
        Thread reader=new Thread(()->{try(InputStream in=p.getInputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(log.size()<65536)log.write(b,0,Math.min(n,65536-log.size()));}}catch(IOException ignored){}});
        reader.start();
        java.util.concurrent.atomic.AtomicReference<Exception> failure=new java.util.concurrent.atomic.AtomicReference<>();
        Thread writer=new Thread(()->{try(OutputStream out=p.getOutputStream()){if(input!=null){byte[] b=new byte[65536];long total=0;int n;while((n=input.read(b))!=-1){total+=n;if(total>length)throw new IOException("Изменился размер APK");out.write(b,0,n);}if(total!=length)throw new IOException("Неполный APK");}}catch(Exception e){failure.set(e);p.destroyForcibly();}});
        writer.start();
        try{
            if(!p.waitFor(input==null?120:900,TimeUnit.SECONDS))throw new IOException("Истекло время ожидания "+args.get(0));
            writer.join(3000);reader.join(3000);
            if(writer.isAlive()||reader.isAlive())throw new IOException("Не завершился обмен данными");
            if(failure.get()!=null)throw failure.get();
            String result=log.toString("UTF-8").trim();
            if(p.exitValue()!=0||!result.startsWith("Success"))throw new IOException(result.isEmpty()?"pm exit "+p.exitValue():result);
            return result;
        }finally{if(p.isAlive())p.destroyForcibly();}
    }
    @Override public void destroy(){System.exit(0);}
}
