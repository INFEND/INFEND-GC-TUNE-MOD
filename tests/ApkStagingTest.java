package com.infend.gctuneadb;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
public final class ApkStagingTest {
    static byte[] zip(Map<String,byte[]> files)throws IOException{ByteArrayOutputStream b=new ByteArrayOutputStream();try(ZipOutputStream z=new ZipOutputStream(b)){for(Map.Entry<String,byte[]> e:files.entrySet()){z.putNextEntry(new ZipEntry(e.getKey()));z.write(e.getValue());z.closeEntry();}}return b.toByteArray();}
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory("apk-test").toFile();
        byte[] apk=zip(Map.of("AndroidManifest.xml",new byte[]{1}));
        check(ApkStaging.prepare(new ByteArrayInputStream(apk),"a.apk",new File(root,"one")).size()==1);
        byte[] split=zip(Map.of("../base.apk",apk,"splits/config.apk",apk));
        List<File> result=ApkStaging.prepare(new ByteArrayInputStream(split),"a.apks",new File(root,"two"));
        check(result.size()==2&&result.get(0).getParentFile().equals(new File(root,"two"))&&!new File(root,"base.apk").exists());
        try{ApkStaging.prepare(new ByteArrayInputStream(zip(Map.of("a.obb",new byte[]{1},"base.apk",apk))),"a.xapk",new File(root,"three"));throw new AssertionError();}catch(IOException expected){}
        try{ApkStaging.prepare(new ByteArrayInputStream(zip(Map.of("a.txt",new byte[]{1}))),"a.apkm",new File(root,"four"));throw new AssertionError();}catch(IOException expected){}
        try{ApkStaging.prepare(new ByteArrayInputStream(new byte[]{1,2}),"a.apk",new File(root,"five"));throw new AssertionError();}catch(IOException expected){}
        System.out.println("PASS: single APK, split archive, path traversal isolation, OBB rejection, empty and malformed archive rejection");
    }
}
