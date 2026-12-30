package com.defha.waffirha.system;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;
import android.widget.RemoteViews;
import com.defha.waffirha.R;
import com.defha.waffirha.core.Logic;
import com.defha.waffirha.core.RuleLogic;
import com.defha.waffirha.data.Store;
import com.defha.waffirha.protection.BlockVpnService;
import com.defha.waffirha.protection.Guard;
import com.defha.waffirha.ui.MainActivity;

// Home-screen widget: protection state, blocked-now count, tap to toggle.
public class WidgetProvider extends AppWidgetProvider {
  public static final String ACTION_TOGGLE="com.defha.waffirha.WIDGET_TOGGLE";
  @Override public void onUpdate(Context c,AppWidgetManager mgr,int[] ids){
    updateAll(c,mgr,ids);
  }
  @Override public void onReceive(Context c,Intent i){
    super.onReceive(c,i);
  }
  static void toggle(Context c){
    if(!Guard.ok(c))return;
    try{
      if(BlockVpnService.running){
        Store.prefs(c).edit().putBoolean("protection",false).apply();
        c.stopService(new Intent(c,BlockVpnService.class));
      }else if(VpnService.prepare(c)!=null||!BlockVpnService.hasAnyRule(c)){
        // Needs consent or a first rule: open the app to finish there.
        Intent open=new Intent(c,MainActivity.class)
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          .putExtra("start_protection",true);
        c.startActivity(open);
      }else{
        Store.prefs(c).edit().putBoolean("protection",true).apply();
        Intent i=new Intent(c,BlockVpnService.class)
          .setAction(BlockVpnService.ACTION_START);
        if(Build.VERSION.SDK_INT>=26)c.startForegroundService(i);
        else c.startService(i);
      }
    }catch(Exception ignored){}
  }
  public static void updateAll(Context c,AppWidgetManager mgr,int[] ids){
    boolean ar=!"en".equals(Store.prefs(c).getString("lang","ar"));
    boolean on=BlockVpnService.running;
    // widget follows the chosen theme/background at next update.
    String bgc=Logic.validBgChoice(Store.prefs(c).getString("bg_choice","default"));
    boolean sysDark=(c.getResources().getConfiguration().uiMode
      &android.content.res.Configuration.UI_MODE_NIGHT_MASK)
      ==android.content.res.Configuration.UI_MODE_NIGHT_YES;
    boolean dark=(!bgc.equals("default")&&!bgc.equals("photo"))
      ?!Logic.bgIsLight(bgc)
      :RuleLogic.resolveDark(Store.prefs(c).getString("theme","system"),sysDark);
    for(int id:ids){
      RemoteViews rv=new RemoteViews(c.getPackageName(),R.layout.widget);
      rv.setInt(R.id.widget_root,"setBackgroundResource",
        dark?R.drawable.widget_bg:R.drawable.widget_bg_light);
      rv.setTextColor(R.id.widget_title,dark?0xFFF2F7FF:0xFF10233B);
      rv.setTextColor(R.id.widget_count,dark?0xFF9DB4CC:0xFF5A6E86);
      rv.setTextViewText(R.id.widget_title,"My Phone");
      rv.setTextViewText(R.id.widget_state,on
        ?(ar?"● الحماية تعمل":"● Protection on")
        :(ar?"○ الحماية متوقفة":"○ Protection off"));
      rv.setTextViewText(R.id.widget_count,on
        ?(ar?BlockVpnService.blockedNowCount+" بلا إنترنت الآن"
            :BlockVpnService.blockedNowCount+" offline now")
        :(ar?"اضغط للتشغيل":"Tap to start"));
      Intent t=new Intent(c,WidgetToggleReceiver.class).setAction(ACTION_TOGGLE);
      PendingIntent pi=PendingIntent.getBroadcast(c,id,t,
        PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
      rv.setOnClickPendingIntent(R.id.widget_root,pi);
      mgr.updateAppWidget(id,rv);
    }
  }
}
