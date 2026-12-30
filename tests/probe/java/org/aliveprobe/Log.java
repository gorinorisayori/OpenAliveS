package org.aliveprobe;

import android.content.Context;
import android.content.SharedPreferences;

/** Keeps the lines on disk, so they are still there after a crash. */
final class Log {
    static synchronized void add(Context context,String line){
        android.util.Log.i("AliveProbe",line);SharedPreferences log=context.getSharedPreferences("log",0);
        String text=log.getString("text","")+new java.text.SimpleDateFormat("HH:mm:ss.S ",java.util.Locale.ROOT).format(new java.util.Date())+line+"\n";
        log.edit().putString("text",text.length()>12000?text.substring(text.length()-12000):text).commit();
    }
    static String text(Context context){return context.getSharedPreferences("log",0).getString("text","");}
    private Log(){}
}
