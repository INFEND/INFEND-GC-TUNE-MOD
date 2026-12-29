package com.infend.gctuneadb;
import android.content.*;
import android.content.pm.PackageInstaller;
import android.widget.Toast;
public final class InstallResultReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context,Intent intent){
        int status=intent.getIntExtra(PackageInstaller.EXTRA_STATUS,PackageInstaller.STATUS_FAILURE);
        if(status==PackageInstaller.STATUS_PENDING_USER_ACTION){
            Intent confirm=intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if(confirm!=null){try{context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}catch(Exception e){Toast.makeText(context,"Открой установщик и повтори установку",Toast.LENGTH_LONG).show();}}
            return;
        }
        String detail=intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
        String result=status==PackageInstaller.STATUS_SUCCESS?"Установка завершена":"Установка не выполнена: "+detail;
        context.getSharedPreferences("installer",0).edit().putString("result",result).apply();
        context.sendBroadcast(new Intent("com.infend.gctuneadb.INSTALL_RESULT").setPackage(context.getPackageName()).putExtra("result",result));
        Toast.makeText(context,result,Toast.LENGTH_LONG).show();
    }
}
