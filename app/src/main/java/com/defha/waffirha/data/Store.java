package com.defha.waffirha.data;

import android.app.AlarmManager;
import android.app.AppOpsManager;
import android.app.PendingIntent;
import android.app.usage.NetworkStats;
import android.app.usage.NetworkStatsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.VpnService;
import android.os.Build;
import android.os.Process;
import com.defha.waffirha.core.RuleLogic;
import com.defha.waffirha.protection.BlockVpnService;
import com.defha.waffirha.protection.ProtectionTileService;
import com.defha.waffirha.system.ScheduleReceiver;
import com.defha.waffirha.system.WidgetProvider;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;


// Shared persistence + engine helpers. Rules live in the same
// "waffirha" prefs; the legacy "blocked" set is migrated once into
// explicit block rules and then kept in sync as a derived view.
public final class Store {
  public static SharedPreferences prefs(Context c){
    return c.getSharedPreferences("waffirha",Context.MODE_PRIVATE);
  }
  public static synchronized Map<String,RuleLogic.AppRule> rules(Context c){
    SharedPreferences p=prefs(c);
    Map<String,RuleLogic.AppRule> out=new TreeMap<>();
    String raw=p.getString("rules_v16","");
    if(raw!=null&&!raw.isEmpty()){
      for(String line:raw.split("\n")){
        RuleLogic.AppRule r=RuleLogic.AppRule.decode(line);
        if(r!=null)out.put(r.pkg,r);
      }
      return out;
    }
    // First run of v1.6: migrate the old block list, lose nothing.
    Set<String> legacy=new HashSet<>(p.getStringSet("blocked",new HashSet<String>()));
    out=RuleLogic.migrateBlocked(legacy);
    if(!out.isEmpty())saveRules(c,out);
    return out;
  }
  public static synchronized void saveRules(Context c,Map<String,RuleLogic.AppRule> rules){
    StringBuilder b=new StringBuilder();
    Set<String> legacy=new HashSet<>();
    for(RuleLogic.AppRule r:rules.values()){
      if(r.isDefault())continue;
      if(b.length()>0)b.append('\n');
      b.append(r.encode());
      if("block".equals(r.mode))legacy.add(r.pkg);
    }
    prefs(c).edit().putString("rules_v16",b.toString())
      .putStringSet("blocked",legacy).apply();
  }
  public static RuleLogic.AppRule rule(Context c,String pkg){
    RuleLogic.AppRule r=rules(c).get(pkg);
    return r!=null?r:new RuleLogic.AppRule(pkg);
  }
  public static synchronized void saveRule(Context c,RuleLogic.AppRule rule){
    Map<String,RuleLogic.AppRule> all=rules(c);
    if(rule.isDefault())all.remove(rule.pkg);else all.put(rule.pkg,rule);
    saveRules(c,all);
  }
  public static synchronized Map<String,RuleLogic.Profile> profiles(Context c){
    Map<String,RuleLogic.Profile> out=new TreeMap<>();
    String raw=prefs(c).getString("profiles_v16","");
    if(raw!=null)for(String line:raw.split("\n")){
      RuleLogic.Profile p=RuleLogic.Profile.decode(line);
      if(p!=null)out.put(p.id,p);
    }
    for(String id:RuleLogic.PROFILE_IDS)
      if(!out.containsKey(id))out.put(id,new RuleLogic.Profile(id));
    return out;
  }
  public static synchronized void saveProfiles(Context c,Map<String,RuleLogic.Profile> profiles){
    StringBuilder b=new StringBuilder();
    for(RuleLogic.Profile p:profiles.values()){
      if(b.length()>0)b.append('\n');b.append(p.encode());
    }
    prefs(c).edit().putString("profiles_v16",b.toString()).apply();
  }
  // Active = manually switched on, or inside its automatic schedule.
  public static Set<String> activeProfiles(Context c,Calendar now){
    SharedPreferences p=prefs(c);
    Set<String> out=new HashSet<>();
    String manual=p.getString("active_profile","");
    if(manual!=null&&!manual.isEmpty())out.add(manual);
    int day=now.get(Calendar.DAY_OF_WEEK);
    int minute=now.get(Calendar.HOUR_OF_DAY)*60+now.get(Calendar.MINUTE);
    for(RuleLogic.Profile pr:profiles(c).values())
      if(pr.autoEnabled&&RuleLogic.inWindow(pr.daysMask,day,pr.startMin,pr.endMin,minute))
        out.add(pr.id);
    return out;
  }
  public static boolean hasUsageAccess(Context c){
    try{
      AppOpsManager ao=(AppOpsManager)c.getSystemService(Context.APP_OPS_SERVICE);
      int mode=ao.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
        android.os.Process.myUid(),c.getPackageName());
      return mode==AppOpsManager.MODE_ALLOWED;
    }catch(Exception e){return false;}
  }
  public static String networkType(Context c){
    try{
      ConnectivityManager cm=(ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE);
      Network n=cm.getActiveNetwork();
      if(n==null)return "none";
      NetworkCapabilities cap=cm.getNetworkCapabilities(n);
      if(cap==null)return "none";
      if(cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))return "wifi";
      if(cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR))return "mobile";
      return "other";
    }catch(Exception e){return "none";}
  }
  // Today's bytes for one uid (wifi+mobile), -1 when unavailable.
  public static long usageTodayForUid(Context c,int uid){
    if(!hasUsageAccess(c))return -1;
    try{
      NetworkStatsManager nsm=(NetworkStatsManager)c.getSystemService(Context.NETWORK_STATS_SERVICE);
      Calendar cal=Calendar.getInstance();
      cal.set(Calendar.HOUR_OF_DAY,0);cal.set(Calendar.MINUTE,0);
      cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0);
      long total=0;int okTypes=0;
      for(int type:new int[]{ConnectivityManager.TYPE_WIFI,ConnectivityManager.TYPE_MOBILE}){
        NetworkStats ns=null;
        try{
          ns=nsm.queryDetailsForUid(type,null,
            cal.getTimeInMillis(),System.currentTimeMillis(),uid);
          NetworkStats.Bucket b=new NetworkStats.Bucket();
          while(ns.hasNextBucket()){ns.getNextBucket(b);
            total+=b.getRxBytes()+b.getTxBytes();}
          okTypes++;
        }catch(Exception ignored){}
        finally{if(ns!=null)try{ns.close();}catch(Exception ignored){}}
      }
      return okTypes==2?total:-1;
    }catch(Exception e){return -1;}
  }
  // Foreground package from usage events, or null when unknown.
  public static String foregroundPackage(Context c,long sinceMs){
    if(!hasUsageAccess(c))return null;
    try{
      UsageStatsManager usm=(UsageStatsManager)c.getSystemService(Context.USAGE_STATS_SERVICE);
      UsageEvents ev=usm.queryEvents(sinceMs,System.currentTimeMillis());
      UsageEvents.Event e=new UsageEvents.Event();
      String fg=null;
      while(ev.hasNextEvent()){
        ev.getNextEvent(e);
        int t=e.getEventType();
        if(t==UsageEvents.Event.ACTIVITY_RESUMED||t==1)fg=e.getPackageName();
        else if((t==UsageEvents.Event.ACTIVITY_PAUSED||t==2
            ||t==UsageEvents.Event.ACTIVITY_STOPPED||t==23)
            &&e.getPackageName()!=null&&e.getPackageName().equals(fg))fg=null;
      }
      return fg;
    }catch(Exception ex){return null;}
  }
  // Next schedule boundary -> one alarm; receiver re-arms after firing.
  public static void scheduleNextAlarm(Context c){
    try{
      SharedPreferences p=prefs(c);
      Calendar now=Calendar.getInstance();
      int minute=now.get(Calendar.HOUR_OF_DAY)*60+now.get(Calendar.MINUTE);
      Set<Integer> bounds=new HashSet<>();
      boolean hasLimit=false;
      for(RuleLogic.AppRule r:rules(c).values())if(r.limitMb>0)hasLimit=true;
      if(hasLimit)bounds.add(0); // midnight: daily limits reset
      for(RuleLogic.Profile pr:profiles(c).values())
        if(pr.autoEnabled){bounds.add(pr.startMin);bounds.add(pr.endMin);}
      for(RuleLogic.AppRule r:rules(c).values())
        if(r.schedEnabled&&"schedule".equals(r.mode)){
          bounds.add(r.startMin);bounds.add(r.endMin);}
      if(p.getBoolean("global_sched",false)){
        bounds.add(p.getInt("global_start",1320));bounds.add(p.getInt("global_end",420));
      }
      if(bounds.isEmpty())return; // nothing scheduled: no daily wakeup
      int wait=RuleLogic.minutesUntilNext(minute,bounds);
      long at=System.currentTimeMillis()+wait*60000L
        -(now.get(Calendar.SECOND)*1000L+now.get(Calendar.MILLISECOND))+2000L;
      AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
      Intent i=new Intent(c,ScheduleReceiver.class).setAction("com.defha.waffirha.SCHEDULE");
      PendingIntent pi=PendingIntent.getBroadcast(c,77,i,
        PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
      boolean exact=false;
      if(Build.VERSION.SDK_INT>=31){
        try{exact=am.canScheduleExactAlarms();}catch(Exception ignored){}
      }else exact=true;
      if(exact)am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);
      else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);
    }catch(Exception ignored){}
  }
  // If protection should be on and VPN consent exists, (re)start engine.
  public static void ensureProtection(Context c){
    try{
      if(!prefs(c).getBoolean("protection",false))return;
      if(rules(c).isEmpty())return;
      if(android.net.VpnService.prepare(c)!=null)return; // needs user consent UI
      Intent i=new Intent(c,BlockVpnService.class).setAction(BlockVpnService.ACTION_START);
      if(Build.VERSION.SDK_INT>=26)c.startForegroundService(i);else c.startService(i);
    }catch(Exception ignored){}
  }
  public static void refreshWidgets(Context c){
    try{
      android.appwidget.AppWidgetManager mgr=android.appwidget.AppWidgetManager.getInstance(c);
      int[] ids=mgr.getAppWidgetIds(new ComponentName(c,WidgetProvider.class));
      if(ids.length>0)WidgetProvider.updateAll(c,mgr,ids);
    }catch(Exception ignored){}
    try{
      if(Build.VERSION.SDK_INT>=24){
        android.service.quicksettings.TileService.requestListeningState(c,
          new ComponentName(c,ProtectionTileService.class));
      }
    }catch(Exception ignored){}
  }
  public static String profileName(String id,boolean ar){
    switch(id==null?"":id){
      case "study":return ar?"دراسة":"Study";
      case "work":return ar?"عمل":"Work";
      case "sleep":return ar?"نوم":"Sleep";
      default:return id==null?"":id;
    }
  }
  public static String modeName(String mode,boolean ar){
    switch(RuleLogic.validMode(mode)){
      case "block":return ar?"محظور دائمًا":"Always blocked";
      case "open":return ar?"مسموح عند الفتح فقط":"Allowed only while open";
      case "schedule":return ar?"حسب الجدول والملفات":"By schedule & profiles";
      default:return ar?"مسموح دائمًا":"Always allowed";
    }
  }
}
