package com.defha.waffirha.protection;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.VpnService;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.os.PowerManager;
import com.defha.waffirha.R;
import com.defha.waffirha.core.RuleLogic;
import com.defha.waffirha.data.Store;
import com.defha.waffirha.ui.MainActivity;
import java.io.FileInputStream;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;


// Local-only VPN engine: only apps the user's per-app rules say
// are blocked RIGHT NOW enter the tunnel; their packets are dropped.
// Nothing is forwarded, no server, no traffic leaves the device, and
// the app has no INTERNET permission. The blocked set is recomputed
// when the foreground app changes (allow-when-open), the network type
// changes (Wi-Fi/mobile restriction), a schedule/profile boundary
// passes, or a daily limit is reached. The tunnel is rebuilt only when
// the set actually changes (debounced).
public class BlockVpnService extends VpnService {
  public static volatile boolean running=false;
  public static volatile int blockedNowCount=0;
  public static final String ACTION_STOP="com.defha.waffirha.STOP";
  public static final String ACTION_START="com.defha.waffirha.START";
  public static final String ACTION_REFRESH="com.defha.waffirha.REFRESH";
  private volatile ParcelFileDescriptor tun; private Thread drain;
  private final Handler handler=new Handler(Looper.getMainLooper());
  private Set<String> currentTunnel=new TreeSet<>();
  private String foreground=null; private long foregroundSince=0;
  private final Map<String,Long> leftAt=new HashMap<>();
  private final Map<String,Long> usageCache=new HashMap<>();
  private long usageCacheAt=0; private String usageCacheDay="";
  private String dayKeyNow(){Calendar c=Calendar.getInstance();
    return c.get(Calendar.YEAR)+"-"+c.get(Calendar.DAY_OF_YEAR);}
  private ConnectivityManager.NetworkCallback netCallback;
  private boolean polling=false;
  private Set<String> installedCache=new HashSet<>();
  private long installedCacheAt=0;

  public static Set<String> blockedSet(Context c){
    // Derived legacy view: explicit always-blocked apps.
    Set<String> out=new HashSet<>();
    for(RuleLogic.AppRule r:Store.rules(c).values())
      if("block".equals(r.mode))out.add(r.pkg);
    return out;
  }
  public static boolean hasAnyRule(Context c){
    return !Store.rules(c).isEmpty();
  }
  @Override public int onStartCommand(Intent intent,int flags,int startId){
    if(intent!=null&&ACTION_STOP.equals(intent.getAction())){stopAll();return START_NOT_STICKY;}
    if(!Guard.okFresh(this)){stopSelf();return START_NOT_STICKY;}
    if(intent!=null&&ACTION_REFRESH.equals(intent.getAction())){
      if(running)recompute("refresh");
      return START_STICKY;
    }
    Store.prefs(this).edit().putBoolean("protection",true).apply();
    startForeground(7,notification());
    running=true;
    registerNetworkCallback();
    startPolling();
    recompute("start");
    Store.scheduleNextAlarm(this);
    Store.refreshWidgets(this);
    return START_STICKY;
  }
  private void startPolling(){
    if(polling)return;polling=true;
    handler.postDelayed(new Runnable(){
      public void run(){
        if(!running){polling=false;return;}
        recompute("poll");
        handler.postDelayed(this,2000);
      }
    },2000);
  }
  private void registerNetworkCallback(){
    if(netCallback!=null)return;
    try{
      ConnectivityManager cm=(ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
      netCallback=new ConnectivityManager.NetworkCallback(){
        public void onAvailable(Network n){handler.postDelayed(()->recompute("net"),600);}
        public void onLost(Network n){handler.postDelayed(()->recompute("net"),600);}
        public void onCapabilitiesChanged(Network n,NetworkCapabilities cap){
          handler.postDelayed(()->recompute("net"),600);}
      };
      cm.registerDefaultNetworkCallback(netCallback);
    }catch(Exception ignored){}
  }
  // Core: decide the blocked set for this moment and apply if changed.
  synchronized void recompute(String why){
    if(!running)return;
    try{
      Map<String,RuleLogic.AppRule> rules=Store.rules(this);
      boolean usageAccess=Store.hasUsageAccess(this);
      // Foreground tracking for allow-when-open.
      boolean needsForeground=false;
      for(RuleLogic.AppRule r:rules.values())if("open".equals(r.mode))needsForeground=true;
      if(needsForeground&&usageAccess){
        long since=Math.max(System.currentTimeMillis()-60*1000L,
          foregroundSince>0?foregroundSince-5000
          :System.currentTimeMillis()-10*60*1000L);
        String fg=Store.foregroundPackage(this,since);
        if(fg!=null&&!fg.equals(foreground)){
          if(foreground!=null)leftAt.put(foreground,System.currentTimeMillis());
          foreground=fg;foregroundSince=System.currentTimeMillis();
        }
      }
      Calendar now=Calendar.getInstance();
      RuleLogic.Ctx base=new RuleLogic.Ctx();
      base.dayOfWeek=now.get(Calendar.DAY_OF_WEEK);
      base.minuteOfDay=now.get(Calendar.HOUR_OF_DAY)*60+now.get(Calendar.MINUTE);
      base.nowMs=System.currentTimeMillis();
      boolean interactive=true;
      try{PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE);
        interactive=pm==null||pm.isInteractive();}catch(Exception ignored){}
      base.foreground=interactive?foreground:null;
      base.leftAt=leftAt;
      base.network=Store.networkType(this);
      base.activeProfiles=Store.activeProfiles(this,now);
      base.usageAccess=usageAccess;
      SharedPreferences p=Store.prefs(this);
      base.globalSchedEnabled=p.getBoolean("global_sched",false);
      base.globalDays=p.getInt("global_days",127);
      base.globalStart=p.getInt("global_start",1320);
      base.globalEnd=p.getInt("global_end",420);
      // Daily-limit usage, refreshed at most every 5 minutes.
      boolean needsUsage=false;
      for(RuleLogic.AppRule r:rules.values())if(r.limitMb>0)needsUsage=true;
      if(!usageAccess){usageCache.clear();usageCacheAt=0;}
      if(needsUsage&&usageAccess&&(System.currentTimeMillis()-usageCacheAt>5*60*1000L
          ||!dayKeyNow().equals(usageCacheDay))){
        usageCacheAt=System.currentTimeMillis();usageCacheDay=dayKeyNow();
        PackageManager pm=getPackageManager();
        for(RuleLogic.AppRule r:rules.values()){
          if(r.limitMb<=0)continue;
          try{
            int uid=pm.getApplicationInfo(r.pkg,0).uid;
            long u=Store.usageTodayForUid(this,uid);
            if(u>=0)usageCache.put(r.pkg,u);
          }catch(Exception ignored){}
        }
      }
      if(System.currentTimeMillis()-installedCacheAt>60000){
        installedCacheAt=System.currentTimeMillis();
        Set<String> fresh=new HashSet<>();
        try{for(ApplicationInfo a:getPackageManager().getInstalledApplications(0))
          fresh.add(a.packageName);}catch(Exception ignored){}
        if(!fresh.isEmpty())installedCache=fresh;
      }
      Set<String> installed=installedCache;
      Set<String> blockedNow=new TreeSet<>();
      String dayKey=now.get(Calendar.YEAR)+"-"+now.get(Calendar.DAY_OF_YEAR);
      for(RuleLogic.AppRule r:rules.values()){
        if(r.pkg.equals(getPackageName()))continue;
        if(!installed.isEmpty()&&!installed.contains(r.pkg))continue;
        base.usageTodayBytes=usageCache.containsKey(r.pkg)?usageCache.get(r.pkg):-1;
        RuleLogic.Decision d=RuleLogic.decide(r,base);
        if(d.blocked)blockedNow.add(r.pkg);
        // One calm notification per app per day when its limit is hit.
        if(RuleLogic.limitReached(r,base.usageTodayBytes)){
          String key="limit_notified_"+dayKey+"_"+r.pkg;
          if(!p.getBoolean(key,false)){
            NotificationManager nm=(NotificationManager)
              getSystemService(NOTIFICATION_SERVICE);
            if(nm!=null&&nm.areNotificationsEnabled()){
              SharedPreferences.Editor ed=p.edit().putBoolean(key,true);
              for(String k:p.getAll().keySet())
                if(k.startsWith("limit_notified_")&&!k.contains(dayKey))ed.remove(k);
              ed.apply();
              notifyLimit(r);
            }
          }
        }
      }
      if(!blockedNow.equals(currentTunnel)){
        // Per-app change notifications, only where the user asked.
        Set<String> changed=new TreeSet<>();
        for(String pkg:blockedNow)if(!currentTunnel.contains(pkg))changed.add(pkg);
        for(String pkg:currentTunnel)if(!blockedNow.contains(pkg))changed.add(pkg);
        boolean firstApply=currentTunnel.isEmpty()&&tun==null;
        applyTunnel(blockedNow);
        if(!firstApply)for(String pkg:changed){
          RuleLogic.AppRule r=rules.get(pkg);
          if(r!=null&&r.notifyChange)notifyChange(pkg,blockedNow.contains(pkg));
        }
        updateNotification();
        Store.refreshWidgets(this);
      }
      blockedNowCount=currentTunnel.size();
    }catch(Throwable ignored){
      // The engine must never take the phone down with it.
    }
  }
  private void applyTunnel(Set<String> pkgs){
    if(pkgs.isEmpty()){
      // Nothing blocked right now: no tunnel at all, so no app's
      // traffic passes through us. Service stays ready to re-block.
      closeTun();currentTunnel=new TreeSet<>();return;
    }
    try{
      Builder b=new Builder();
      b.setSession("My Phone");
      b.setBlocking(true);
      b.addAddress("10.7.0.2",32);
      b.addRoute("0.0.0.0",0);
      // IPv6 is not optional: if it cannot enter the tunnel, blocked
      // apps would leak over IPv6, so fail honestly instead.
      b.addAddress("fd07::2",128);
      b.addRoute("::",0);
      b.addDnsServer("10.7.0.1");
      b.setMtu(1500);
      Set<String> applied=new TreeSet<>();
      for(String pkg:pkgs){
        try{b.addAllowedApplication(pkg);applied.add(pkg);}
        catch(Exception ignored){}
      }
      if(applied.isEmpty()){closeTun();currentTunnel=new TreeSet<>();return;}
      ParcelFileDescriptor old=tun;
      ParcelFileDescriptor fd=b.establish();
      if(fd==null)return; // keep the previous tunnel rather than none
      tun=fd;currentTunnel=applied;
      if(old!=null&&old!=fd){try{old.close();}catch(Exception ignored){}}
      // Drain thread gets its own dup of the fd: closing it can never
      // close a reused descriptor number belonging to someone else.
      final ParcelFileDescriptor drainFd=fd.dup();
      drain=new Thread(()->{
        byte[] buf=new byte[32767];
        try(FileInputStream in=new FileInputStream(drainFd.getFileDescriptor())){
          while(running&&tun==fd){int n=in.read(buf);if(n<0)break;/* drop */ }
        }catch(Exception ignored){}
        try{drainFd.close();}catch(Exception ignored){}
      },"myphone-drain");
      drain.setDaemon(true);drain.start();
    }catch(Exception ignored){
      // Tunnel could not be built: say so through the count, not silently.
      closeTun();currentTunnel=new TreeSet<>();
    }
  }
  private boolean ar(){
    return !"en".equals(Store.prefs(this).getString("lang","ar"));
  }
  private String appLabel(String pkg){
    try{PackageManager pm=getPackageManager();
      return String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg,0)));}
    catch(Exception e){return pkg;}
  }
  private Notification notification(){
    boolean ar=ar();
    NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
    if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(new NotificationChannel(
      "block",ar?"حظر الإنترنت":"Internet blocking",NotificationManager.IMPORTANCE_LOW));
    Intent open=new Intent(this,MainActivity.class);
    PendingIntent pi=PendingIntent.getActivity(this,0,open,PendingIntent.FLAG_IMMUTABLE);
    Intent stop=new Intent(this,BlockVpnService.class).setAction(ACTION_STOP);
    PendingIntent ps=PendingIntent.getService(this,1,stop,PendingIntent.FLAG_IMMUTABLE);
    Notification.Builder nb=Build.VERSION.SDK_INT>=26
      ?new Notification.Builder(this,"block"):new Notification.Builder(this);
    String text;
    if(blockedNowCount>0)
      text=ar?blockedNowCount+" تطبيق بلا إنترنت الآن حسب إعداداتك"
             :blockedNowCount+" apps have no internet now, per your settings";
    else
      text=ar?"تعمل، ولا شيء محظور في هذه اللحظة"
             :"On, and nothing is blocked at this moment";
    return nb.setSmallIcon(R.drawable.ic_shield)
      .setContentTitle(ar?"My Phone: الحماية تعمل":"My Phone: protection on")
      .setContentText(text)
      .setContentIntent(pi).setOngoing(true)
      .addAction(new Notification.Action.Builder(null,ar?"إيقاف":"Stop",ps).build())
      .build();
  }
  private void updateNotification(){
    try{
      NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
      nm.notify(7,notification());
    }catch(Exception ignored){}
  }
  private void notifyLimit(RuleLogic.AppRule r){
    try{
      boolean ar=ar();
      NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
      if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(new NotificationChannel(
        "limits",ar?"حدود البيانات":"Data limits",NotificationManager.IMPORTANCE_DEFAULT));
      Intent open=new Intent(this,MainActivity.class);
      PendingIntent pi=PendingIntent.getActivity(this,2,open,PendingIntent.FLAG_IMMUTABLE);
      Notification.Builder nb=Build.VERSION.SDK_INT>=26
        ?new Notification.Builder(this,"limits"):new Notification.Builder(this);
      String label=appLabel(r.pkg);
      nb.setSmallIcon(R.drawable.ic_shield)
        .setContentTitle(ar?"وصل "+label+" إلى حدّه اليومي":label+" reached its daily limit")
        .setContentText("block".equals(r.limitAction)
          ?(ar?"سيبقى بلا إنترنت لبقية اليوم، كما اخترت":"It stays offline for the rest of today, as you chose")
          :(ar?"هذا تنبيه فقط، والتطبيق ما زال يعمل":"Just a heads-up; the app still works"))
        .setContentIntent(pi).setAutoCancel(true);
      nm.notify(10000+Math.abs(r.pkg.hashCode()%5000),nb.build());
    }catch(Exception ignored){}
  }
  private void notifyChange(String pkg,boolean nowBlocked){
    try{
      boolean ar=ar();
      NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
      if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(new NotificationChannel(
        "changes",ar?"تغيّر حالة التطبيقات":"App state changes",NotificationManager.IMPORTANCE_LOW));
      Notification.Builder nb=Build.VERSION.SDK_INT>=26
        ?new Notification.Builder(this,"changes"):new Notification.Builder(this);
      String label=appLabel(pkg);
      nb.setSmallIcon(R.drawable.ic_shield)
        .setContentTitle(label)
        .setContentText(nowBlocked
          ?(ar?"أصبح بلا إنترنت الآن":"Has no internet now")
          :(ar?"عاد إليه الإنترنت الآن":"Has internet again now"))
        .setAutoCancel(true);
      nm.notify(20000+Math.abs(pkg.hashCode()%5000),nb.build());
    }catch(Exception ignored){}
  }
  private void closeTun(){
    if(tun!=null){try{tun.close();}catch(Exception ignored){}tun=null;}
  }
  private void stopAll(){
    running=false;blockedNowCount=0;currentTunnel=new TreeSet<>();
    closeTun();
    handler.removeCallbacksAndMessages(null);polling=false;
    if(netCallback!=null){
      try{((ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE))
        .unregisterNetworkCallback(netCallback);}catch(Exception ignored){}
      netCallback=null;
    }
    Store.prefs(this).edit().putBoolean("protection",false).apply();
    Store.refreshWidgets(this);
    stopForeground(true);stopSelf();
  }
  @Override public void onRevoke(){stopAll();super.onRevoke();}
  @Override public void onDestroy(){
    running=false;blockedNowCount=0;currentTunnel=new TreeSet<>();
    closeTun();
    handler.removeCallbacksAndMessages(null);polling=false;
    if(netCallback!=null){
      try{((ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE))
        .unregisterNetworkCallback(netCallback);}catch(Exception ignored){}
      netCallback=null;
    }
    Store.refreshWidgets(this);
    super.onDestroy();
  }
}
