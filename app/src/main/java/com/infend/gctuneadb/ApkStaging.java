package com.infend.gctuneadb;
import java.io.*;
import java.util.*;
import java.util.zip.*;

final class ApkStaging {
    static final long LIMIT=4L*1024*1024*1024;
    static final int MAX_FILES=64;
    static List<File> prepare(InputStream source,String name,File dir)throws IOException{
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Не удалось создать временную папку");
        List<File> out=new ArrayList<>();
        long[] total={0};
        String lower=name.toLowerCase(Locale.ROOT);
        try{
            if(lower.endsWith(".apk")){
                File f=new File(dir,"part0.apk");out.add(f);try(InputStream in=source){copy(in,f,total);}
            }else if(lower.endsWith(".apks")||lower.endsWith(".apkm")||lower.endsWith(".xapk")){
                try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(source))){
                    ZipEntry entry;int seen=0;
                    while((entry=zip.getNextEntry())!=null){
                        if(++seen>4096)throw new IOException("Слишком много файлов в архиве");
                        String e=entry.getName().toLowerCase(Locale.ROOT);
                        if(!entry.isDirectory()&&e.endsWith(".obb"))throw new IOException("Архив содержит OBB: установщик поддерживает только APK");
                        if(!entry.isDirectory()&&e.endsWith(".apk")){
                            if(out.size()>=MAX_FILES)throw new IOException("Слишком много APK");
                            File f=new File(dir,"part"+out.size()+".apk");out.add(f);copy(zip,f,total);
                        }else{
                            byte[] b=new byte[16384];int n;while((n=zip.read(b))!=-1){total[0]+=n;if(total[0]>LIMIT)throw new IOException("Архив слишком большой");}
                        }
                        zip.closeEntry();
                    }
                }
            }else{source.close();throw new IOException("Формат не поддерживается");}
            if(out.isEmpty())throw new IOException("В архиве нет APK");
            for(File f:out)try(ZipFile apk=new ZipFile(f)){if(apk.getEntry("AndroidManifest.xml")==null)throw new IOException("Некорректный APK");}
            return out;
        }catch(IOException|RuntimeException e){for(File f:out)f.delete();throw e;}
    }
    private static void copy(InputStream in,File f,long[] total)throws IOException{
        try(OutputStream out=new BufferedOutputStream(new FileOutputStream(f))){
            byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){
                total[0]+=n;if(total[0]>LIMIT)throw new IOException("Размер превышает 4 ГиБ");out.write(b,0,n);
            }
        }
    }
}
