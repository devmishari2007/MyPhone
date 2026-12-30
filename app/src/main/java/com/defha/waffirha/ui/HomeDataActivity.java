package com.defha.waffirha.ui;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.AppOpsManager;
import android.app.Dialog;
import android.app.usage.NetworkStats;
import android.app.usage.NetworkStatsManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.ColorDrawable;
import android.net.ConnectivityManager;
import android.net.VpnService;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.Process;
import android.os.StatFs;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import com.defha.waffirha.R;
import com.defha.waffirha.core.Logic;
import com.defha.waffirha.core.RuleLogic;
import com.defha.waffirha.data.Store;
import com.defha.waffirha.protection.BlockVpnService;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;







/** Home tab, app list (Data tab) and protection start/stop. */
public abstract class HomeDataActivity extends ShellActivity {
  long totalRam(){ActivityManager am=(ActivityManager)getSystemService(ACTIVITY_SERVICE);
    ActivityManager.MemoryInfo mi=new ActivityManager.MemoryInfo();am.getMemoryInfo(mi);return mi.totalMem;}
  long availRam(){ActivityManager am=(ActivityManager)getSystemService(ACTIVITY_SERVICE);
    ActivityManager.MemoryInfo mi=new ActivityManager.MemoryInfo();am.getMemoryInfo(mi);return mi.availMem;}
  StatFs statFs(){return new StatFs(Environment.getDataDirectory().getPath());}
  Intent batteryIntent(){return registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));}
  int batteryPct(){Intent i=batteryIntent();if(i==null)return -1;int l=i.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),s=i.getIntExtra(BatteryManager.EXTRA_SCALE,100);
    return (l<0||s<=0)?-1:Math.round(l*100f/s);}
  DisplayMetrics metrics(){DisplayMetrics m=new DisplayMetrics();getWindowManager().getDefaultDisplay().getRealMetrics(m);return m;}
  float refreshHz(){try{return getWindowManager().getDefaultDisplay().getRefreshRate();}catch(Exception e){return 60;}}
  String deviceName(){String m=Build.MODEL==null?"":Build.MODEL;String mf=Build.MANUFACTURER==null?"":Build.MANUFACTURER;
    return m.toLowerCase(Locale.ROOT).startsWith(mf.toLowerCase(Locale.ROOT))?m:(mf+" "+m).trim();}
  boolean hasUsageAccess(){
    AppOpsManager ao=(AppOpsManager)getSystemService(APP_OPS_SERVICE);
    int mode=ao.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,android.os.Process.myUid(),getPackageName());
    return mode==AppOpsManager.MODE_ALLOWED;
  }
  // today's usage split by network, straight from the system
  // counter since midnight. Null when Usage access is missing, so the UI
  // asks for it instead of showing an invented zero.
  Logic.UsageSplit todayUsageSplit(){
    if(!hasUsageAccess())return null;
    try{
      NetworkStatsManager nsm=(NetworkStatsManager)getSystemService(NETWORK_STATS_SERVICE);
      Calendar c=Calendar.getInstance();c.set(Calendar.HOUR_OF_DAY,0);c.set(Calendar.MINUTE,0);
      c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);
      Logic.UsageSplit split=new Logic.UsageSplit();
      boolean any=false;
      for(int type:new int[]{ConnectivityManager.TYPE_WIFI,ConnectivityManager.TYPE_MOBILE}){
        try{NetworkStats.Bucket b=nsm.querySummaryForDevice(type,null,c.getTimeInMillis(),System.currentTimeMillis());
          split.add(type,b.getRxBytes(),b.getTxBytes());any=true;}catch(Exception ignored){}
      }
      return any?split:null;
    }catch(Exception e){return null;}
  }
  long todayUsage(){
    Logic.UsageSplit sp=todayUsageSplit();
    return sp==null?-1:sp.total();
  }
  String usageSplitLine(Logic.UsageSplit sp){
    if(sp==null)return T("فعّل وصول الاستخدام لعرضه","Enable Usage access to show it");
    return "Wi-Fi "+Logic.fmtBytes(sp.wifi())+" · "
      +T("جوال ","Mobile ")+Logic.fmtBytes(sp.mobile());
  }
  // Measured vs nominal, said in one honest line wherever space appears.
  String storageLine(long totalBytes,long freeBytes){
    int nominal=Logic.nominalStorageGb(totalBytes);
    return T("المقاس ","Measured ")+Logic.fmtBytes(totalBytes)
      +(nominal>0?T(" · الاسمي التقريبي "," · nominal approx. ")+nominal+" GB":"")
      +" · "+T("متاح ","free ")+Logic.fmtBytes(freeBytes);
  }
  String ramLine(long totalBytes,long availBytes){
    int nominal=Logic.nominalRamGb(totalBytes);
    return T("المقاس ","Measured ")+Logic.fmtBytes(totalBytes)
      +(nominal>0?T(" · الاسمي التقريبي "," · nominal approx. ")+nominal+" GB":"")
      +" · "+T("متاح الآن ","available now ")+Logic.fmtBytes(availBytes);
  }
  // Detail sheet: where today's bytes actually went, per app and network.
  void usageDetailSheet(){
    safeRun(T("استهلاك اليوم","Today's usage"),()->{
      LinearLayout c=col();
      final LinearLayout body=col();c.addView(body);
      body.addView(tv(T("جارٍ قراءة عدّاد النظام…","Reading the system counter…"),13,MUT,false));
      final Dialog d=bottomSheet(T("استهلاك اليوم بالتفصيل","Today's usage in detail"),c);
      bg.execute(()->{
        final Logic.UsageSplit split=todayUsageSplit();
        final List<String[]> top=new ArrayList<>(); // label, wifi, mobile
        if(split!=null){
          try{
            NetworkStatsManager nsm=(NetworkStatsManager)getSystemService(NETWORK_STATS_SERVICE);
            Calendar cal=Calendar.getInstance();cal.set(Calendar.HOUR_OF_DAY,0);
            cal.set(Calendar.MINUTE,0);cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0);
            long from=cal.getTimeInMillis(),now=System.currentTimeMillis();
            Map<Integer,long[]> byUid=new HashMap<>();
            for(int type:new int[]{ConnectivityManager.TYPE_WIFI,ConnectivityManager.TYPE_MOBILE}){
              try{
                NetworkStats ns=nsm.querySummary(type,null,from,now);
                NetworkStats.Bucket b=new NetworkStats.Bucket();
                while(ns.hasNextBucket()){ns.getNextBucket(b);
                  long[] v=byUid.get(b.getUid());
                  if(v==null){v=new long[2];byUid.put(b.getUid(),v);}
                  v[type==ConnectivityManager.TYPE_WIFI?0:1]+=b.getRxBytes()+b.getTxBytes();}
                ns.close();
              }catch(Exception ignored){}
            }
            Map<Integer,String> labelByUid=new HashMap<>();
            for(Logic.AppItem a:apps)if(!labelByUid.containsKey(a.uid))labelByUid.put(a.uid,a.label);
            List<Map.Entry<Integer,long[]>> entries=new ArrayList<>(byUid.entrySet());
            Collections.sort(entries,(x,y)->Long.compare(
              y.getValue()[0]+y.getValue()[1],x.getValue()[0]+x.getValue()[1]));
            PackageManager pm=getPackageManager();
            for(Map.Entry<Integer,long[]> e:entries){
              long tot=e.getValue()[0]+e.getValue()[1];
              if(tot<=0||top.size()>=10)continue;
              String label=labelByUid.get(e.getKey());
              if(label==null){
                if(e.getKey()==0)label=T("النواة (نظام)","Kernel (system)");
                else if(e.getKey()==1000)label=T("نظام أندرويد","Android system");
                else{
                  String[] pkgs=null;
                  try{pkgs=pm.getPackagesForUid(e.getKey());}catch(Exception ignored){}
                  label=pkgs!=null&&pkgs.length>0?pkgs[0]:("UID "+e.getKey());
                }
              }
              top.add(new String[]{label,Logic.fmtBytes(e.getValue()[0]),
                Logic.fmtBytes(e.getValue()[1]),Logic.fmtBytes(tot)});
            }
          }catch(Exception ignored){}
        }
        ui.post(()->{
          if(!d.isShowing())return;
          body.removeAllViews();
          if(split==null){
            body.addView(tv(T("فعّل «وصول الاستخدام» ليقرأ التطبيق عدّاد النظام ويعرض استهلاك اليوم. بدون التفعيل لا نعرض رقمًا من عندنا.",
              "Enable Usage access so the app can read the system counter and show today's usage. Without it we show no number of our own."),14,TX,false));
            Button en=btn(T("تفعيل وصول الاستخدام","Enable Usage access"),GN,0xFF06281A);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
            lp.setMargins(0,dp(12),0,0);en.setLayoutParams(lp);
            en.setOnClickListener(v->{d.dismiss();openUsageAccess();});
            body.addView(en);
            return;
          }
          LinearLayout head=row();
          head.addView(iconChipKind("chart",LI,44));
          LinearLayout hm=col();hm.setPadding(dp(12),0,0,0);
          hm.addView(tv(T("المجموع اليوم: ","Total today: ")+Logic.fmtBytes(split.total()),17,TX,true));
          hm.addView(tv(T("من عدّاد النظام منذ منتصف الليل · آخر قراءة ","From the system counter since midnight · read at ")
            +new SimpleDateFormat("HH:mm:ss",Locale.US).format(new Date()),12,MUT,false));
          head.addView(hm,new LinearLayout.LayoutParams(0,-2,1));
          body.addView(head);
          String[][] rows={
            {"Wi-Fi",Logic.fmtBytes(split.wifi()),
             T("تنزيل ","Down ")+Logic.fmtBytes(split.wifiRx)+" · "+T("رفع ","Up ")+Logic.fmtBytes(split.wifiTx)},
            {T("بيانات الجوال","Mobile data"),Logic.fmtBytes(split.mobile()),
             T("تنزيل ","Down ")+Logic.fmtBytes(split.mobileRx)+" · "+T("رفع ","Up ")+Logic.fmtBytes(split.mobileTx)}};
          for(String[] r:rows){
            LinearLayout rowL=row();rowL.setPadding(0,dp(9),0,dp(2));
            rowL.addView(iconChipKind(r[0].equals("Wi-Fi")?"wifi":"signal",CY,36));
            LinearLayout mid=col();mid.setPadding(dp(10),0,dp(8),0);
            mid.addView(tv(r[0],15,TX,true));mid.addView(tv(r[2],12,MUT,false));
            rowL.addView(mid,new LinearLayout.LayoutParams(0,-2,1));
            rowL.addView(tv(r[1],16,LI,true));
            body.addView(rowL);
          }
          body.addView(tv(T("أكثر التطبيقات استهلاكًا اليوم","Top apps today"),15,TX,true));
          if(top.isEmpty())
            body.addView(tv(T("النظام لم يعطِ تفصيلًا بالتطبيقات لهذا اليوم بعد.",
              "The system has no per-app detail for today yet."),13,MUT,false));
          for(String[] t:top){
            LinearLayout rowL=row();rowL.setPadding(0,dp(7),0,dp(7));
            LinearLayout mid=col();
            TextView nm=tv(t[0],14,TX,true);nm.setSingleLine(true);
            nm.setEllipsize(TextUtils.TruncateAt.END);mid.addView(nm);
            mid.addView(tv("Wi-Fi "+t[1]+" · "+T("جوال ","Mobile ")+t[2],12,MUT,false));
            rowL.addView(mid,new LinearLayout.LayoutParams(0,-2,1));
            rowL.addView(tv(t[3],14,CY,true));
            body.addView(rowL);
          }
          body.addView(tv(T("الوحدات هنا GiB (خطوات 1024). إن عرض نظام هاتفك GB فقد يختلف الرقم قليلًا، والاستهلاك نفسه واحد. قارن بنفسك من الزر التالي.",
            "Units here are GiB (steps of 1024). If your system shows GB the figure may differ slightly; the usage itself is the same. Compare it yourself below."),12,MUT,false));
          Button sys=btn(T("فتح «استخدام البيانات» في النظام للمقارنة","Open system Data usage to compare"),CARD,CY);
          LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
          lp.setMargins(0,dp(12),0,0);sys.setLayoutParams(lp);
          sys.setOnClickListener(v->{d.dismiss();openShortcut(Logic.shortcut("dataUsage"));});
          body.addView(sys);
        });
      });
    });
  }
  void openUsageAccess(){
    try{startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));}
    catch(Exception e){toast(T("افتح إعدادات الهاتف، ثم «وصول الاستخدام»، وفعّل My Phone.","Open your phone settings, then Usage access, and enable My Phone."));}
  }

  // ---------- Home (v1.3 redesign) ----------
  View homeView(){
    LinearLayout page=col();page.setPadding(0,dp(6),0,dp(16));
    // Hero: device + big protection status + one clear action.
    LinearLayout hero=card();hero.setBackground(grad(HERO1,HERO2,HERO_LINE,26));
    LinearLayout hTop=row();
    hTop.addView(iconChipKind("shield",CY,48));
    LinearLayout hMid=col();hMid.setPadding(dp(12),0,0,0);
    hMid.addView(tv(deviceName(),21,TX,true));
    hMid.addView(tv("Android "+Build.VERSION.RELEASE+" · "+chipLabel(),13,MUT,false));
    hTop.addView(hMid,new LinearLayout.LayoutParams(0,-2,1));
    hero.addView(hTop);
    homeStatusTv=tv("",17,TX,true);homeStatusTv.setPadding(0,dp(14),0,dp(2));
    hero.addView(homeStatusTv);
    LinearLayout stats=row();stats.setPadding(0,dp(6),0,dp(4));
    homeBlockedTv=tv("",14,CY,true);
    stats.addView(homeBlockedTv,new LinearLayout.LayoutParams(0,-2,1));
    hero.addView(stats);
    // today's usage split, tappable for the full detail. The old
    // single figure silently merged Wi-Fi with mobile data.
    LinearLayout usageBox=col();usageBox.setClickable(true);pressScale(usageBox);
    usageBox.setBackground(ripple(round(CHIP_BG,LINE,16),16));
    usageBox.setPadding(dp(14),dp(10),dp(14),dp(10));
    LinearLayout uTop=row();
    uTop.addView(iconChipKind("chart",LI,34));
    homeUsageTv=tv("",15,LI,true);homeUsageTv.setPadding(dp(10),0,dp(8),0);
    uTop.addView(homeUsageTv,new LinearLayout.LayoutParams(0,-2,1));
    uTop.addView(tv(T("التفاصيل ‹","Details ›"),12,CY,true));
    usageBox.addView(uTop);
    homeUsageSplitTv=tv("",12.5f,TX,false);homeUsageSplitTv.setPadding(0,dp(6),0,0);
    usageBox.addView(homeUsageSplitTv);
    usageBox.addView(tv(T("من عدّاد النظام منذ منتصف الليل","From the system counter since midnight"),11,MUT,false));
    usageBox.setOnClickListener(v->usageDetailSheet());
    LinearLayout.LayoutParams ubp=new LinearLayout.LayoutParams(-1,-2);
    ubp.setMargins(0,dp(4),0,dp(12));usageBox.setLayoutParams(ubp);
    hero.addView(usageBox);
    homeToggleBtn=btn("",GN,0xFF06281A);homeToggleBtn.setTextSize(16);
    homeToggleBtn.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(56)));
    homeToggleBtn.setOnClickListener(v->toggleProtection());
    hero.addView(homeToggleBtn);
    page.addView(hero);
    homeProfilesHost=col();page.addView(homeProfilesHost);
    // Quick actions 2x2 with drawn icon chips.
    page.addView(sectionTitle(T("إجراءات سريعة","Quick actions")));
    String[][] quick={
      {"shield",T("حظر البيانات","Block data"),T("اختر تطبيقات واقطع إنترنتها","Pick apps and cut their internet"),"1"},
      {"gear",T("فتح النظام","Open System"),T("أقسام إعدادات هاتفك مباشرة","Your phone's settings sections"),"2"},
      {"star",T("تقييم الهاتف","Phone evaluation"),T("درجة من قياسات جهازك","Score from your device's measurements"),"32"},
      {"device",T("معلومات الجهاز","Device info"),T("سوفت وير وهارد وير وشبكة","Software, hardware & network"),"30"}};
    int[] qColors={CY,PU,AM,GN};
    for(int r=0;r<2;r++){
      LinearLayout rowL=row();rowL.setPadding(dp(14),0,dp(14),0);
      for(int c=0;c<2;c++){
        final String[] q=quick[r*2+c];
        LinearLayout tile=col();tile.setClickable(true);pressScale(tile);
        tile.setBackground(ripple(grad(CARD2,CARD,LINE,22),22));
        tile.setPadding(dp(14),dp(14),dp(14),dp(14));tile.setElevation(dp(3));
        tile.addView(iconChipKind(q[0],qColors[r*2+c],44));
        TextView qt=tv(q[1],16,TX,true);qt.setPadding(0,dp(10),0,dp(2));tile.addView(qt);
        tile.addView(tv(q[2],12,MUT,false));
        tile.setOnClickListener(v->{int code=Integer.parseInt(q[3]);
          if(code>=30)goDevice(code-30);else showTab(code);});
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
        lp.setMargins(dp(4),dp(4),dp(4),dp(4));tile.setLayoutParams(lp);rowL.addView(tile);
      }
      page.addView(rowL);
    }
    // live ring tiles: battery, free storage, available RAM, heat.
    LinearLayout liveHead=row();liveHead.setPadding(dp(16),dp(14),dp(16),dp(4));
    liveHead.addView(tv(T("جهازك الآن","Your device now"),15,CY,true),
      new LinearLayout.LayoutParams(0,-2,1));
    homeReadTv=tv("",11,MUT,false);liveHead.addView(homeReadTv);
    FrameLayout rf=new FrameLayout(this);rf.setClickable(true);pressScale(rf);
    rf.setBackground(ripple(round(CHIP_BG,LINE,14),14));
    rf.setContentDescription(T("تحديث القراءات","Refresh readings"));
    IconView rfIcon=new IconView("refresh",CY);
    rf.addView(rfIcon,new FrameLayout.LayoutParams(dp(20),dp(20),Gravity.CENTER));
    LinearLayout.LayoutParams rflp=new LinearLayout.LayoutParams(dp(40),dp(36));
    rflp.setMargins(dp(8),0,0,0);rf.setLayoutParams(rflp);
    rf.setOnClickListener(v->{lastReadMs=System.currentTimeMillis();refreshHomeLive();
      showBanner(T("أُعيدت قراءة جهازك الآن","Your device was re-read just now"),0,null);});
    liveHead.addView(rf);
    page.addView(liveHead);
    String[][] tiles={
      {"battery",T("البطارية","Battery")},{"storage",T("التخزين المتاح","Free storage")},
      {"apps",T("الرام المتاح","Available RAM")},{"temp",T("الحرارة","Temperature")}};
    int[] tColors={GN,PU,CY,AM};
    for(int r=0;r<2;r++){
      LinearLayout rowL=row();rowL.setPadding(dp(14),0,dp(14),0);
      for(int c=0;c<2;c++){
        int idx=r*2+c;
        LinearLayout tile=col();tile.setBackground(grad(CARD2,CARD,LINE,20));
        tile.setPadding(dp(14),dp(12),dp(14),dp(12));tile.setElevation(dp(2));
        LinearLayout tr=row();tr.addView(iconChipKind(tiles[idx][0],tColors[idx],34));
        TextView lab=tv("  "+tiles[idx][1],12.5f,MUT,true);tr.addView(lab);
        tile.addView(tr);
        FrameLayout ringHost=new FrameLayout(this);
        homeRings[idx]=new MiniRing();
        ringHost.addView(homeRings[idx],new FrameLayout.LayoutParams(dp(76),dp(76),Gravity.CENTER));
        homeRingVals[idx]=tv("—",16,TX,true);homeRingVals[idx].setGravity(Gravity.CENTER);
        ringHost.addView(homeRingVals[idx],
          new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER));
        LinearLayout.LayoutParams rhp=new LinearLayout.LayoutParams(-1,dp(84));
        rhp.setMargins(0,dp(6),0,dp(2));ringHost.setLayoutParams(rhp);
        tile.addView(ringHost);
        homeRingSubs[idx]=tv("",11,MUT,false);homeRingSubs[idx].setGravity(Gravity.CENTER);
        tile.addView(homeRingSubs[idx]);
        if(idx==1){tile.setClickable(true);pressScale(tile);
          tile.setOnClickListener(v->openStorageScreen());}
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
        lp.setMargins(dp(4),dp(4),dp(4),dp(4));tile.setLayoutParams(lp);rowL.addView(tile);
      }
      page.addView(rowL);
    }
    // Blocked apps preview.
    homeBlockedHost=col();page.addView(homeBlockedHost);
    page.addView(sourceRow(()->refreshHomeLive()));
    ScrollView sv=scroll(page);tabScrolls[0]=sv;
    refreshHomeLive();
    return sv;
  }
  void refreshHomeLive(){
    if(homeStatusTv==null)return;
    boolean on=BlockVpnService.running;
    int blocked=Store.rules(this).size();
    homeStatusTv.setText(on?T("الحماية تعمل","Protection is on"):T("الحماية متوقفة","Protection is off"));
    homeStatusTv.setTextColor(on?GN:AM);
    homeBlockedTv.setText(T("لها إعدادات: ","With rules: ")+blocked
      +(BlockVpnService.running?T(" · بلا إنترنت الآن: "," · offline now: ")+BlockVpnService.blockedNowCount:""));
    // Usage counter read off the UI thread; the split replaces the old
    // merged figure and says where it came from.
    if(homeUsageTv!=null){
      homeUsageTv.setText(T("استهلاك اليوم: جارٍ القراءة…","Today: reading…"));
      bg.execute(()->{
        final Logic.UsageSplit split=todayUsageSplit();
        ui.post(()->{
          if(homeUsageTv==null)return;
          if(split==null){
            homeUsageTv.setText(T("استهلاك اليوم: فعّل وصول الاستخدام","Today: enable Usage access"));
            if(homeUsageSplitTv!=null)homeUsageSplitTv.setText(
              T("اضغط لعرض التفاصيل وتفعيل الوصول","Tap for details and to enable access"));
          }else{
            homeUsageTv.setText(T("استهلاك اليوم: ","Today: ")+Logic.fmtBytes(split.total()));
            if(homeUsageSplitTv!=null)homeUsageSplitTv.setText(usageSplitLine(split)
              +" · "+T("تنزيل ","down ")+Logic.fmtBytes(Math.max(0,split.wifiRx)+Math.max(0,split.mobileRx))
              +" · "+T("رفع ","up ")+Logic.fmtBytes(Math.max(0,split.wifiTx)+Math.max(0,split.mobileTx)));
          }
        });
      });
    }
    if(homeToggleBtn!=null){
      homeToggleBtn.setText(on?T("إيقاف الحماية","Stop protection"):T("تشغيل الحماية","Start protection"));
      homeToggleBtn.setTextColor(on?RD:0xFF06281A);
      homeToggleBtn.setBackground(ripple(on?grad(BADGE_BLOCK_BG,BADGE_BLOCK_BG,RD,16):grad(0xFF1ED598,LI,0,16),16));
    }
    // Live rings from real readings, each sub-line naming its source.
    try{
      int pct=batteryPct();
      Intent bat=batteryIntent();
      int status=bat==null?-1:bat.getIntExtra(BatteryManager.EXTRA_STATUS,-1);
      int temp10=bat==null?-1:bat.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,-1);
      StatFs sf=statFs();long stoTotal=sf.getTotalBytes(),stoFree=sf.getAvailableBytes();
      long ramTotal=totalRam(),ramAvail=availRam();
      if(homeReadTv!=null)homeReadTv.setText(T("آخر قراءة ","Read ")+nowTime());
      if(homeRings[0]!=null){
        homeRings[0].setFraction(pct<0?0:pct/100f,pct>=0&&pct<20?RD:GN);
        homeRingVals[0].setText(pct<0?na():pct+"%");
        homeRingSubs[0].setText(status==BatteryManager.BATTERY_STATUS_CHARGING
          ?T("يشحن الآن — من النظام","Charging now — from system")
          :status==BatteryManager.BATTERY_STATUS_FULL?T("ممتلئة — من النظام","Full — from system")
          :T("من نظام الهاتف","From the phone system"));
      }
      if(homeRings[1]!=null){
        homeRings[1].setFraction(Logic.fractionOf(stoFree,stoTotal),PU);
        homeRingVals[1].setText(Logic.fmtBytes(stoFree));
        homeRingSubs[1].setText(T("مقاس ","Measured ")+Logic.fmtBytes(stoTotal)
          +(Logic.nominalStorageGb(stoTotal)>0?T(" · اسمي تقريبي "," · nominal approx. ")
            +Logic.nominalStorageGb(stoTotal)+" GB":""));
      }
      if(homeRings[2]!=null){
        homeRings[2].setFraction(Logic.fractionOf(ramAvail,ramTotal),CY);
        homeRingVals[2].setText(Logic.fmtBytes(ramAvail));
        homeRingSubs[2].setText(T("مقاس ","Measured ")+Logic.fmtBytes(ramTotal)
          +(Logic.nominalRamGb(ramTotal)>0?T(" · اسمي تقريبي "," · nominal approx. ")
            +Logic.nominalRamGb(ramTotal)+" GB":""));
      }
      if(homeRings[3]!=null){
        double tempC=temp10>=0?temp10/10.0:-1;
        homeRings[3].setFraction(Logic.tempFraction(tempC),
          tempC>=42?RD:tempC>=38?AM:GN);
        homeRingVals[3].setText(tempC<0?na():String.format(Locale.US,"%.1f°",tempC));
        homeRingSubs[3].setText(T("حرارة البطارية من النظام","Battery temperature from system"));
      }
    }catch(Throwable ignored){}
    renderHomeProfiles();
    if(homeBlockedHost!=null){
      homeBlockedHost.removeAllViews();
      if(blocked>0){
        LinearLayout c=card();c.setClickable(true);pressScale(c);
        c.setBackground(ripple(grad(CARD2,CARD,LINE,22),22));
        c.addView(tv(T("تطبيقات لها إعدادات خاصة ("+blocked+")","Apps with their own settings ("+blocked+")"),16,TX,true));
        int shown=0;
        for(Logic.AppItem a:apps){
          if(!a.blocked||shown>=5)continue;
          LinearLayout r=row();r.setPadding(0,dp(6),0,0);
          ImageView iv=new ImageView(this);
          loadIconAsync(iv,a.pkg);
          r.addView(iv,new LinearLayout.LayoutParams(dp(30),dp(30)));
          TextView nm=tv("  "+a.label,14,TX,false);nm.setSingleLine(true);
          nm.setEllipsize(TextUtils.TruncateAt.END);
          r.addView(nm,new LinearLayout.LayoutParams(0,-2,1));
          r.addView(tv(modeBadge(a.mode),12,modeColor(a.mode),true));
          c.addView(r);shown++;
        }
        if(shown==0)c.addView(tv(T("اضغط لعرضها في قسم البيانات","Tap to view them in Data"),13,MUT,false));
        else if(blocked>shown)c.addView(tv(T("و"+(blocked-shown)+" غيرها — اضغط للعرض الكامل",
          "and "+(blocked-shown)+" more — tap for the full list"),12,MUT,false));
        c.setOnClickListener(v->{filter="blocked";
          if(filterBtn!=null)filterBtn.setText(filterLabel()+" ▾");
          showTab(1);refreshData();});
        homeBlockedHost.addView(c);
      }
    }
  }
  String modeBadge(String mode){
    switch(RuleLogic.validMode(mode)){
      case "block":return T("محظور","Blocked");
      case "open":return T("عند الفتح","While open");
      case "schedule":return T("بالجدول","Scheduled");
      default:return T("مسموح","Allowed");
    }
  }
  int modeColor(String mode){
    switch(RuleLogic.validMode(mode)){
      case "block":return RD;case "open":return AM;case "schedule":return PU;
      default:return GN;
    }
  }
  void renderHomeProfiles(){
    if(homeProfilesHost==null)return;
    homeProfilesHost.removeAllViews();
    Set<String> active=Store.activeProfiles(this,Calendar.getInstance());
    LinearLayout c=card();
    LinearLayout r=row();
    r.addView(iconChipKind("clock",PU,44));
    LinearLayout mid=col();mid.setPadding(dp(12),0,dp(8),0);
    mid.addView(tv(T("الملفات: دراسة · عمل · نوم","Profiles: study · work · sleep"),16,TX,true));
    mid.addView(tv(active.isEmpty()
      ?T("لا ملف يعمل الآن — اضغط ملفًا لتفعيله فورًا","No profile active — tap one to turn it on now")
      :T("يعمل الآن: ","Active now: ")+joinProfileNames(active),12,active.isEmpty()?MUT:GN,true));
    r.addView(mid,new LinearLayout.LayoutParams(0,-2,1));
    Button edit=btn(T("إعدادات","Settings"),CARD,CY);edit.setTextSize(12);
    edit.setOnClickListener(v->profilesSheet());
    r.addView(edit);c.addView(r);
    LinearLayout chips=row();chips.setPadding(0,dp(10),0,0);
    String manual=prefs.getString("active_profile","");
    for(final String pid:RuleLogic.PROFILE_IDS){
      boolean on=active.contains(pid);
      Button b=btn(Store.profileName(pid,ar),on?BADGE_ALLOW_BG:CARD,on?GN:TX);
      b.setTextSize(13);
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
      lp.setMargins(dp(3),0,dp(3),0);b.setLayoutParams(lp);
      b.setOnClickListener(v->safeRun(T("الملفات","profiles"),()->{
        boolean isManual=pid.equals(prefs.getString("active_profile",""));
        prefs.edit().putString("active_profile",isManual?"":pid).apply();
        showBanner(isManual?T("أوقفنا ملف "+Store.profileName(pid,true)+".",
                              "Turned off the "+Store.profileName(pid,false)+" profile.")
                           :T("فعّلنا ملف "+Store.profileName(pid,true)+" الآن. تطبيقاته بوضع «حسب الجدول» بلا إنترنت حتى توقفه.",
                              "The "+Store.profileName(pid,false)+" profile is on now. Its scheduled apps are offline until you turn it off."),0,null);
        refreshEngine();renderHomeProfiles();
      }));
      chips.addView(b);
    }
    c.addView(chips);
    homeProfilesHost.addView(c);
  }
  String joinProfileNames(Set<String> ids){
    StringBuilder b=new StringBuilder();
    for(String id:RuleLogic.PROFILE_IDS)if(ids.contains(id)){
      if(b.length()>0)b.append(" · ");b.append(Store.profileName(id,ar));}
    return b.toString();
  }
  // Nudge the running engine (or start it) after any rule change.
  void refreshEngine(){
    Store.scheduleNextAlarm(this);
    if(BlockVpnService.running){
      try{startService(new Intent(this,BlockVpnService.class)
        .setAction(BlockVpnService.ACTION_REFRESH));}catch(Exception ignored){}
      ui.postDelayed(()->refreshProtectionUi(),800);
    }
    Store.refreshWidgets(this);
  }
  String chipLabel(){
    String soc=Build.VERSION.SDK_INT>=31?Build.SOC_MODEL:"";
    return Logic.chipName(soc,Build.HARDWARE);
  }

  // ---------- Apps loading ----------
  void loadAppsAsync(){
    bg.execute(()->{try{loadAppsWork();}catch(Throwable t){
      ui.post(()->showBanner(T("ما قدرنا نقرأ قائمة التطبيقات الآن. أعد فتح التطبيق.",
        "We could not read the app list just now. Please reopen the app."),1,null));
    }});
  }
  void loadAppsWork(){
      List<Logic.AppItem> list=new ArrayList<>();
      Map<String,RuleLogic.AppRule> rulesMap=Store.rules(this);
      usageAccess=hasUsageAccess();
      Map<String,Long> lastUsed=new HashMap<>();Map<Integer,Long> usageByUid=new HashMap<>();
      if(usageAccess){
        try{
          UsageStatsManager usm=(UsageStatsManager)getSystemService(USAGE_STATS_SERVICE);
          long now=System.currentTimeMillis();
          for(UsageStats s:usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY,now-14L*24*3600*1000,now))
            lastUsed.put(s.getPackageName(),Math.max(lastUsed.containsKey(s.getPackageName())?lastUsed.get(s.getPackageName()):0,s.getLastTimeUsed()));
        }catch(Exception ignored){}
        try{
          NetworkStatsManager nsm=(NetworkStatsManager)getSystemService(NETWORK_STATS_SERVICE);
          long now=System.currentTimeMillis();long from=now-30L*24*3600*1000;
          for(int type:new int[]{ConnectivityManager.TYPE_WIFI,ConnectivityManager.TYPE_MOBILE}){
            try{
              NetworkStats ns=nsm.querySummary(type,null,from,now);NetworkStats.Bucket b=new NetworkStats.Bucket();
              while(ns.hasNextBucket()){ns.getNextBucket(b);
                long cur=usageByUid.containsKey(b.getUid())?usageByUid.get(b.getUid()):0;
                usageByUid.put(b.getUid(),cur+b.getRxBytes()+b.getTxBytes());}
              ns.close();
            }catch(Exception ignored){}
          }
        }catch(Exception ignored){}
      }
      PackageManager pm=getPackageManager();
      for(ApplicationInfo ai:pm.getInstalledApplications(0)){
        if(ai.packageName.equals(getPackageName()))continue;
        boolean system=(ai.flags&ApplicationInfo.FLAG_SYSTEM)!=0;
        int cat=Build.VERSION.SDK_INT>=26?ai.category:-1;
        Logic.AppItem a=new Logic.AppItem(ai.packageName,String.valueOf(pm.getApplicationLabel(ai)),
          Logic.categorize(ai.packageName,cat,system),system);
        a.catInferred=Logic.isCategoryInferred(ai.packageName,cat,system);
        a.uid=ai.uid;
        RuleLogic.AppRule rr=rulesMap.get(ai.packageName);
        a.mode=rr!=null?rr.mode:"allow";a.blocked=!a.mode.equals("allow");
        a.critical=Logic.isCritical(ai.packageName);
        a.lastUsed=lastUsed.containsKey(ai.packageName)?lastUsed.get(ai.packageName):-1;
        a.usage=usageByUid.containsKey(ai.uid)?usageByUid.get(ai.uid):-1;
        list.add(a);
      }
      ui.post(()->safeRun(T("تحميل التطبيقات","loading apps"),()->{apps=list;appsLoaded=true;if(tab==1)refreshData();refreshHomeLive();}));
  }
  String catName(String c){
    switch(c){
      case "social":return T("تواصل","Social");case "media":return T("وسائط","Media");
      case "games":return T("ألعاب","Games");case "news":return T("أخبار","News");
      case "maps":return T("خرائط","Maps");case "productivity":return T("إنتاجية","Productivity");
      case "accessibility":return T("إمكانية وصول","Accessibility");case "system":return T("نظام","System");
      default:return T("أخرى","Other");
    }
  }
  List<Logic.AppItem> visibleApps(){
    List<Logic.AppItem> v=Logic.filter(apps,query,filter,System.currentTimeMillis());
    Logic.sort(v,sortMode);return v;
  }

  // ---------- Data screen ----------
  View dataView(){
    LinearLayout page=col();page.setPadding(0,dp(4),0,0);
    LinearLayout head=col();head.setPadding(dp(14),0,dp(14),0);
    LinearLayout r1=row();
    EditText search=new EditText(this);
    search.setHint(T("ابحث عن تطبيق…","Search apps…"));search.setText(query);
    search.setTextColor(TX);search.setHintTextColor(MUT);search.setSingleLine(true);
    search.setBackground(round(CARD,LINE,16));search.setPadding(dp(14),dp(8),dp(14),dp(8));
    search.addTextChangedListener(new TextWatcher(){
      public void beforeTextChanged(CharSequence s,int a,int b,int c){}
      public void onTextChanged(CharSequence s,int a,int b,int c){
        query=s.toString();
        final int token=++searchDebounceToken;
        ui.postDelayed(()->{if(token==searchDebounceToken)refreshData();},140);
      }
      public void afterTextChanged(Editable s){}});
    boolean on=BlockVpnService.running;
    Button global=btn(on?T("الحماية: تعمل","Protection: ON"):T("الحماية: متوقفة","Protection: OFF"),
      on?BADGE_ALLOW_BG:BANNER_WARN,on?GN:AM);
    dataGlobalBtn=global;
    global.setOnClickListener(v->toggleProtection());
    r1.addView(search,new LinearLayout.LayoutParams(0,-2,1));
    LinearLayout.LayoutParams gl=new LinearLayout.LayoutParams(-2,-2);gl.setMargins(dp(8),0,0,0);
    global.setLayoutParams(gl);r1.addView(global);
    head.addView(r1);
    TextView note=tv(T("اضغط زر الترس أو اضغط مطولًا على أي تطبيق لإعداداته الخاصة: حظر دائم، أو سماح عند الفتح فقط، أو جدولة وملفات وحدّ بيانات. ويبقى كل شيء داخل هاتفك فقط. التصنيف يأتي من التطبيق نفسه، وإن كان تقديرًا منا كتبنا بجانبه «تصنيف تقريبي». الاستهلاك من هاتفك لآخر 30 يومًا، Wi-Fi والجوال معًا في صف كل تطبيق.",
      "Tap the gear or long-press any app for its own settings: always blocked, allowed only while open, or schedules, profiles and a data limit. Everything stays inside your phone only. Categories come from the app itself; if we estimated one, it is labelled \u201cestimated category\u201d. Usage is your phone\u2019s last-30-days figure, Wi-Fi and mobile together in each app row."),12,AM,false);
    note.setPadding(0,dp(6),0,dp(2));head.addView(note);
    LinearLayout r2=row();
    Button fBtn=btn(filterLabel()+" ▾",CARD,TX);fBtn.setOnClickListener(v->pickFilter());
    Button sBtn=btn(sortLabel()+" ▾",CARD,TX);sBtn.setOnClickListener(v->pickSort());
    filterBtn=fBtn;sortBtn=sBtn;
    Button selBtn=btn(T("تحديد ▾","Select ▾"),CARD,TX);selBtn.setOnClickListener(v->pickSelect());
    for(Button b:new Button[]{fBtn,sBtn,selBtn}){
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(3),dp(4),dp(3),dp(4));
      b.setLayoutParams(lp);r2.addView(b);
    }
    head.addView(r2);
    countsTv=tv("",12,MUT,false);head.addView(countsTv);
    loadBar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
    loadBar.setIndeterminate(true);loadBar.setVisibility(appsLoaded?View.GONE:View.VISIBLE);
    head.addView(loadBar,new LinearLayout.LayoutParams(-1,dp(6)));
    if(!usageAccess){
      Button u=btn(T("فعّل وصول الاستخدام لعرض النشاط والاستهلاك الحقيقي","Enable Usage access for real activity & usage"),CARD,CY);
      u.setOnClickListener(v->openUsageAccess());
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(4),0,dp(4));u.setLayoutParams(lp);
      head.addView(u);
    }
    page.addView(head);
    appList=new ListView(this);appList.setDivider(new ColorDrawable(LINE));appList.setDividerHeight(1);
    appList.setSelector(new ColorDrawable(CHIP_BG));appList.setDrawSelectorOnTop(false);
    appList.setBackgroundColor(BG);
    adapter=new AppAdapter();appList.setAdapter(adapter);
    page.addView(appList,new LinearLayout.LayoutParams(-1,0,1));
    LinearLayout bottom=row();bottom.setPadding(dp(12),dp(8),dp(12),dp(8));bottom.setBackgroundColor(NAV_BG);
    blockBtn=btn("",RD,0xFF2A060B);allowBtn=btn("",GN,0xFF06281A);
    blockBtn.setOnClickListener(v->applySelection(true));
    allowBtn.setOnClickListener(v->applySelection(false));
    LinearLayout.LayoutParams bl=new LinearLayout.LayoutParams(0,-2,1);bl.setMargins(dp(4),0,dp(4),0);
    blockBtn.setLayoutParams(bl);allowBtn.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
    bottom.addView(blockBtn);bottom.addView(allowBtn);
    page.addView(bottom);
    tabScrolls[1]=null;
    refreshData();
    final int pos=prefs.getInt("data_list_pos",0),top=prefs.getInt("data_list_top",0);
    if(pos>0)appList.post(()->{try{appList.setSelectionFromTop(
      Logic.clampIndex(pos,adapter.getCount()),top);}catch(Throwable ignored){}});
    return page;
  }
  String filterLabel(){
    switch(filter){
      case "user":return T("المستخدم","User");case "system":return T("النظام","System");
      case "social":return T("تواصل","Social");case "media":return T("وسائط وألعاب","Media & Games");
      case "blocked":return T("المحظورة","Blocked");case "active":return T("النشطة","Active");
      default:return T("الكل","All");
    }
  }
  String sortLabel(){
    switch(sortMode){
      case "name":return T("بالاسم","By Name");case "category":return T("بالتصنيف","By Category");
      case "usage":return T("بالاستهلاك","By Usage");default:return T("بالنشاط","By Activity");
    }
  }
  void pick(String title,String[] labels,String[] values,String current,java.util.function.Consumer<String> cb){
    LinearLayout c=col();
    final Dialog[] holder=new Dialog[1];
    for(int i=0;i<labels.length;i++){
      final String val=values[i];boolean cur=val.equals(current);
      Button b=btn((cur?"✓ ":"")+labels[i],cur?CARD2:CARD,cur?CY:TX);
      b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);b.setTextSize(15);
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(4),0,dp(4));
      b.setLayoutParams(lp);
      b.setOnClickListener(v->{holder[0].dismiss();cb.accept(val);});
      c.addView(b);
    }
    holder[0]=bottomSheet(title,c);
  }
  void pickFilter(){
    pick(T("التصنيف","Category"),
      new String[]{T("الكل","All"),T("المستخدم","User"),T("تواصل","Social"),T("النشطة","Active"),
        T("المحظورة","Blocked"),T("وسائط وألعاب","Media & Games"),T("النظام","System")},
      new String[]{"all","user","social","active","blocked","media","system"},filter,
      v->{filter=v;if(filterBtn!=null)filterBtn.setText(filterLabel()+" ▾");refreshData();});
  }
  void pickSort(){
    pick(T("الفرز","Sort"),
      new String[]{T("بالنشاط","By Activity"),T("بالتصنيف","By Category"),T("بالاسم","By Name"),T("بالاستهلاك","By Usage")},
      new String[]{"activity","category","name","usage"},sortMode,
      v->{sortMode=v;if(sortBtn!=null)sortBtn.setText(sortLabel()+" ▾");refreshData();});
  }
  void pickSelect(){
    pick(T("تحديد","Select"),
      new String[]{T("تحديد الكل الظاهر","Select all shown"),T("غير الأساسي","Non-essential"),T("مسح التحديد","Clear selection")},
      new String[]{"all","non","clear"},"",
      v->{
        if(v.equals("all"))for(Logic.AppItem a:((AppAdapter)adapter).items)a.selected=true;
        else if(v.equals("non")){int n=0;for(Logic.AppItem a:apps){a.selected=Logic.isNonEssential(a,getPackageName());if(a.selected)n++;}
          toast(T("تم تحديد "+n+" تطبيقًا من الوسائط والألعاب والأخبار وغيرها، وتركنا تطبيقات التواصل الأساسية.","Selected "+n+" media, game, news and similar apps; essential communication apps were left alone."));}
        else for(Logic.AppItem a:apps)a.selected=false;
        refreshData();
      });
  }
  void refreshData(){
    safeRun(T("البيانات","Data"),()->refreshDataInner());
  }
  void updateDataCounts(){
    if(countsTv==null||blockBtn==null||allowBtn==null)return;
    int blocked=0,active=0,sel=0;long now=System.currentTimeMillis();
    for(Logic.AppItem a:apps){if(a.blocked)blocked++;if(a.selected)sel++;
      if(a.lastUsed>0&&now-a.lastUsed<7L*24*3600*1000)active++;}
    countsTv.setText(appsLoaded?
      T("لها إعدادات: "+blocked+" · النشطة: "+(usageAccess?active:"—")+" · الكل: "+apps.size(),
        "With settings: "+blocked+" · Active: "+(usageAccess?active:"—")+" · All: "+apps.size())
      :T("جارٍ تحميل التطبيقات…","Loading apps…"));
    blockBtn.setText(T("حظر المحددة ("+sel+")","Block selected ("+sel+")"));
    allowBtn.setText(T("السماح للمحددة ("+sel+")","Allow selected ("+sel+")"));
    blockBtn.setEnabled(sel>0);allowBtn.setEnabled(sel>0);
    blockBtn.setAlpha(sel>0?1f:0.45f);allowBtn.setAlpha(sel>0?1f:0.45f);
    if(loadBar!=null)loadBar.setVisibility(appsLoaded?View.GONE:View.VISIBLE);
    refreshPill();
  }
  void refreshDataInner(){
    if(adapter==null)return;
    // filtering/sorting runs off the UI thread; stale results from
    // fast typing are discarded by token, and list position is kept.
    final int token=++dataReqToken;
    final List<Logic.AppItem> snapshot=new ArrayList<>(apps);
    final String q=query,f=filter,sm=sortMode;
    final int pos=appList==null?0:appList.getFirstVisiblePosition();
    View first=appList==null?null:appList.getChildAt(0);
    final int top=first==null?0:first.getTop()-appList.getPaddingTop();
    dataBg.execute(()->{
      List<Logic.AppItem> v=Logic.filter(snapshot,q,f,System.currentTimeMillis());
      Logic.sort(v,sm);
      ui.post(()->{
        if(token!=dataReqToken||adapter==null)return;
        ((AppAdapter)adapter).items=v;adapter.notifyDataSetChanged();
        if(appList!=null&&adapter.getCount()>0){
          final int fpos=Logic.clampIndex(pos,adapter.getCount());
          appList.post(()->{try{appList.setSelectionFromTop(fpos,top);}catch(Throwable ignored){}});
        }
        updateDataCounts();
      });
    });
  }
  class AppAdapter extends BaseAdapter{
    List<Logic.AppItem> items=new ArrayList<>();
    public int getCount(){return items.size();}
    public Object getItem(int i){return items.get(i);}
    public long getItemId(int i){return i;}
    public boolean hasStableIds(){return false;}
    class Holder{
      LinearLayout row;ImageView icon;TextView name,sub,badge,check;FrameLayout gear;
      Logic.AppItem item;
    }
    public View getView(int i,View convert,ViewGroup parent){
      try{return getViewInner(i,convert,parent);}
      catch(Throwable e){
        TextView t=tv(T("هذا التطبيق ما ظهر الآن","This app did not appear just now"),13,MUT,true);
        t.setPadding(dp(14),dp(14),dp(14),dp(14));return t;
      }
    }
    View getViewInner(int i,View convert,ViewGroup parent){
      final Holder h;
      if(convert!=null&&convert.getTag() instanceof Holder){
        h=(Holder)convert.getTag();
      }else{
        h=new Holder();
        h.row=row();h.row.setPadding(dp(14),dp(10),dp(14),dp(10));
        h.row.setMinimumHeight(dp(62));
        h.icon=new ImageView(HomeDataActivity.this);
        h.row.addView(h.icon,new LinearLayout.LayoutParams(dp(42),dp(42)));
        LinearLayout mid=col();mid.setPadding(dp(12),0,dp(8),0);
        h.name=tv("",15,TX,true);h.name.setSingleLine(true);
        h.name.setEllipsize(TextUtils.TruncateAt.END);
        h.sub=tv("",12,MUT,false);h.sub.setSingleLine(true);
        h.sub.setEllipsize(TextUtils.TruncateAt.END);
        mid.addView(h.name);mid.addView(h.sub);
        h.row.addView(mid,new LinearLayout.LayoutParams(0,-2,1));
        h.badge=tv("",12,GN,true);h.badge.setPadding(dp(10),dp(4),dp(10),dp(4));
        h.row.addView(h.badge);
        h.gear=new FrameLayout(HomeDataActivity.this);
        IconView gearIcon=new IconView("gear",CY);
        h.gear.addView(gearIcon,new FrameLayout.LayoutParams(dp(24),dp(24),Gravity.CENTER));
        h.gear.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(44)));
        h.gear.setContentDescription(T("إعدادات هذا التطبيق","This app's settings"));
        h.gear.setOnClickListener(v->{if(h.item!=null)appSettingsSheet(h.item);});
        h.row.addView(h.gear);
        h.check=checkView(false);
        LinearLayout.LayoutParams cbl=new LinearLayout.LayoutParams(dp(30),dp(30));
        cbl.setMargins(dp(8),0,0,0);h.check.setLayoutParams(cbl);
        h.row.addView(h.check);
        h.row.setTag(h);
        // One listener for the row's whole life; it acts on the item
        // currently bound to this recycled row and updates only itself.
        h.row.setOnClickListener(v->{
          if(h.item==null)return;
          h.item.selected=!h.item.selected;
          updateCheck(h.check,h.item.selected);
          updateDataCounts();
        });
        h.row.setOnLongClickListener(v->{
          if(h.item!=null)appSettingsSheet(h.item);
          return true;
        });
      }
      Logic.AppItem a=items.get(i);
      h.item=a;
      loadIconAsync(h.icon,a.pkg);
      h.name.setText(a.label);
      h.sub.setText(catName(a.cat)+(a.catInferred?T(" (تصنيف تقريبي)"," (estimated category)"):"")
        +(a.system?T(" · من النظام"," · System"):"")
        +(a.usage>=0?" · "+Logic.fmtBytes(a.usage)+T(" خلال 30 يومًا"," in 30 days"):""));
      if(badgeBlockedBg==null){
        badgeBlockedBg=round(BADGE_BLOCK_BG,RD,16);
        badgeAllowedBg=round(BADGE_ALLOW_BG,GN,16);
      }
      h.badge.setText(modeBadge(a.mode));
      h.badge.setTextColor(modeColor(a.mode));
      h.badge.setBackground(a.mode.equals("allow")?badgeAllowedBg:badgeBlockedBg);
      updateCheck(h.check,a.selected);
      return h.row;
    }
  }
  void applySelection(boolean block){
    List<Logic.AppItem> sel=new ArrayList<>();
    for(Logic.AppItem a:apps)if(a.selected)sel.add(a);
    if(sel.isEmpty())return;
    boolean hasCritical=false;for(Logic.AppItem a:sel)if(a.critical)hasCritical=true;
    if(block&&hasCritical){
      LinearLayout c=col();
      c.addView(tv(T("اخترت تطبيقات مهمة للهاتف، مثل الاتصال والرسائل والإعدادات. إذا حظرت إنترنتها فقد تتوقف بعض خدماتها. هل تريد المتابعة؟",
        "You selected important phone apps, such as calls, messages and settings. Blocking their internet may stop some of their services. Would you like to continue?"),14,TX,false));
      Button yes=btn(T("نعم، احظرها","Yes, block them"),RD,0xFF2A060B);
      Button no=btn(T("لا، رجوع","No, go back"),CARD,TX);
      for(Button b:new Button[]{yes,no}){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(8),0,0);
        b.setLayoutParams(lp);c.addView(b);}
      final Dialog d=bottomSheet(T("انتبه قليلًا","A quick heads-up"),c);
      yes.setOnClickListener(v->{d.dismiss();doApply(sel,true);});
      no.setOnClickListener(v->d.dismiss());
    }else doApply(sel,block);
  }
  void doApply(List<Logic.AppItem> sel,boolean block){
    Map<String,RuleLogic.AppRule> all=Store.rules(this);
    for(Logic.AppItem a:sel){
      RuleLogic.AppRule r=all.containsKey(a.pkg)?all.get(a.pkg):new RuleLogic.AppRule(a.pkg);
      r.mode=block?"block":"allow";
      if(r.isDefault())all.remove(a.pkg);else all.put(a.pkg,r);
      a.mode=r.mode;a.blocked=!a.mode.equals("allow");a.selected=false;
    }
    Store.saveRules(this,all);
    int n=all.size();
    showBanner(block?T("أصبحت محظورة دائمًا ("+n+" تطبيقًا له إعدادات)"+(BlockVpnService.running?" — والحماية طبّقتها الآن":" — شغّل الحماية ليبدأ الحظر"),
                       "Now always blocked ("+n+" apps with settings)"+(BlockVpnService.running?" — protection applied it now":" — start protection to begin"))
               :T("أصبحت مسموحة دائمًا، وبقيت إعداداتها الأخرى كما هي.","Now always allowed; their other settings stay as they were."),0,null);
    refreshEngine();
    refreshData();refreshHomeLive();
  }
  // ---------- Protection control ----------
  void toggleProtection(){
    safeRun(T("الحماية","protection"),()->{
      if(BlockVpnService.running)stopProtection();else startProtection(true);});
  }
  void startProtection(boolean interactive){
    if(!BlockVpnService.hasAnyRule(this)){
      if(interactive){toast(T("اختر تطبيقًا واحدًا على الأقل من قائمة البيانات، أو افتح إعداداته بزر الترس واختر وضعه.","Choose at least one app from the Data list, or open its gear settings and pick its mode."));showTab(1);}
      return;
    }
    Intent prep=VpnService.prepare(this);
    if(prep!=null){if(interactive)startActivityForResult(prep,42);return;}
    if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
      requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},7);
    Intent i=new Intent(this,BlockVpnService.class).setAction(BlockVpnService.ACTION_START);
    if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);
    prefs.edit().putBoolean("protection",true).apply();
    ui.postDelayed(()->refreshProtectionUi(),600);
  }
  void stopProtection(){
    Intent i=new Intent(this,BlockVpnService.class).setAction(BlockVpnService.ACTION_STOP);
    startService(i);
    prefs.edit().putBoolean("protection",false).apply();
    ui.postDelayed(()->refreshProtectionUi(),400);
  }
  // Update every protection indicator in place; no tab is rebuilt.
  void refreshProtectionUi(){
    refreshPill();refreshHomeLive();refreshSystemLive();
    if(dataGlobalBtn!=null){
      boolean on=BlockVpnService.running;
      dataGlobalBtn.setText(on?T("الحماية: تعمل","Protection: ON"):T("الحماية: متوقفة","Protection: OFF"));
      dataGlobalBtn.setTextColor(on?GN:AM);
      dataGlobalBtn.setBackground(ripple(grad(on?BADGE_ALLOW_BG:BANNER_WARN,CARD,on?GN:AM,16),16));
    }
    if(tab==1)updateDataCounts();
  }
  @Override protected void onActivityResult(int req,int res,Intent data){
    super.onActivityResult(req,res,data);
    if(req==61&&res==RESULT_OK&&data!=null&&data.getData()!=null){saveBgPhotoFrom(data.getData());return;}
    if(req==51&&res==RESULT_OK&&data!=null&&data.getData()!=null){writeBackup(data.getData());return;}
    if(req==52&&res==RESULT_OK&&data!=null&&data.getData()!=null){readBackup(data.getData());return;}
    if(req==42){
      if(res==RESULT_OK)startProtection(false);
      else toast(T("الحظر يحتاج موافقتك على اتصال محلي داخل الهاتف. بدون الموافقة لن يعمل الحظر، ولن يتغير شيء آخر.","Blocking needs your approval for a local connection inside the phone. Without it, blocking will not run and nothing else changes."));
    }
  }

  // ---------- System: open real Settings sections, no scary grant ----------
  TextView sectionTitle(String s){TextView t=tv(s,15,CY,true);t.setPadding(dp(16),dp(14),dp(16),dp(4));return t;}
}
