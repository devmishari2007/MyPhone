package com.defha.waffirha.core;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.Supplier;

// Pure logic, no Android deps: unit-tested on JVM.
public final class Logic {
  public static final class AppItem {
    public String pkg,label,cat,mode="allow"; public boolean system,blocked,selected,critical,catInferred;
    public long lastUsed=-1, usage=-1; public int uid;
    public AppItem(String p,String l,String c,boolean s){pkg=p;label=l;cat=c;system=s;}
  }
  static final Set<String> SOCIAL=new HashSet<>(Arrays.asList(
    "com.whatsapp","com.whatsapp.w4b","org.telegram.messenger","org.telegram.messenger.web","com.instagram.android","com.facebook.katana","com.facebook.orca","com.twitter.android","com.zhiliaoapp.musically","com.ss.android.ugc.trill","com.snapchat.android","com.discord","com.reddit.frontpage","com.linkedin.android","com.pinterest","org.thoughtcrime.securesms","com.viber.voip","jp.naver.line.android","com.skype.raider","com.google.android.apps.messaging","com.google.android.gm"));
  static final Set<String> MEDIA=new HashSet<>(Arrays.asList(
    "com.google.android.youtube","com.netflix.mediaclient","com.spotify.music","com.google.android.apps.photos","com.google.android.music","com.amazon.avod.thirdpartyclient","tv.twitch.android.app","com.disney.disneyplus"));
  static final Set<String> ESSENTIAL=new HashSet<>(Arrays.asList(
    "com.whatsapp","com.whatsapp.w4b","org.telegram.messenger","com.google.android.apps.messaging","com.google.android.dialer","com.android.dialer","com.android.settings","com.google.android.gm","com.android.chrome","com.google.android.packageinstaller"));
  // androidCategory: ApplicationInfo.category (-1 undefined,0 game,1 audio,2 video,3 image,4 social,5 news,6 maps,7 productivity,8 accessibility)
  public static String categorize(String pkg,int androidCategory,boolean system){
    if(SOCIAL.contains(pkg)||pkg.contains("telegram"))return "social";
    if(MEDIA.contains(pkg))return "media";
    switch(androidCategory){
      case 0:return "games"; case 1:case 2:case 3:return "media"; case 4:return "social";
      case 5:return "news"; case 6:return "maps"; case 7:return "productivity"; case 8:return "accessibility";
      default:return system?"system":"other";
    }
  }
  public static boolean isCritical(String pkg){
    return pkg.equals("com.android.settings")||pkg.contains("dialer")||pkg.equals("com.android.server.telecom")
      ||pkg.equals("com.google.android.apps.messaging")||pkg.equals("com.android.mms")||pkg.equals("com.android.systemui")
      ||pkg.equals("com.google.android.packageinstaller")||pkg.equals("com.android.packageinstaller");
  }
  public static boolean isNonEssential(AppItem a,String ownPkg){
    if(a.system||a.pkg.equals(ownPkg)||ESSENTIAL.contains(a.pkg)||a.critical)return false;
    return a.cat.equals("media")||a.cat.equals("games")||a.cat.equals("news")||a.cat.equals("other");
  }
  public static List<AppItem> filter(List<AppItem> in,String query,String filter,long now){
    String q=query==null?"":query.trim().toLowerCase(Locale.ROOT);
    List<AppItem> out=new ArrayList<>();
    for(AppItem a:in){
      if(!q.isEmpty()&&!a.label.toLowerCase(Locale.ROOT).contains(q)&&!a.pkg.toLowerCase(Locale.ROOT).contains(q))continue;
      boolean ok=true;
      if(filter.equals("user"))ok=!a.system;
      else if(filter.equals("system"))ok=a.system;
      else if(filter.equals("social"))ok=a.cat.equals("social");
      else if(filter.equals("media"))ok=a.cat.equals("media")||a.cat.equals("games");
      else if(filter.equals("blocked"))ok=a.blocked;
      else if(filter.equals("active"))ok=a.lastUsed>0&&(now-a.lastUsed)<7L*24*3600*1000;
      if(ok)out.add(a);
    }
    return out;
  }
  public static void sort(List<AppItem> list,String mode){
    Collections.sort(list,(a,b)->{
      if(mode.equals("name"))return a.label.compareToIgnoreCase(b.label);
      if(mode.equals("category")){int c=a.cat.compareTo(b.cat);return c!=0?c:a.label.compareToIgnoreCase(b.label);}
      if(mode.equals("usage")){int c=Long.compare(b.usage,a.usage);return c!=0?c:a.label.compareToIgnoreCase(b.label);}
      // activity: blocked first, then most recently used, then name
      if(a.blocked!=b.blocked)return a.blocked?-1:1;
      int c=Long.compare(b.lastUsed,a.lastUsed);return c!=0?c:a.label.compareToIgnoreCase(b.label);
    });
  }
  // VPN decision: only blocked, installed, non-own packages enter the tunnel.
  public static List<String> vpnPackages(Collection<String> blocked,Set<String> installed,String ownPkg){
    TreeSet<String> out=new TreeSet<>();
    if(blocked!=null)for(String p:blocked)if(p!=null&&!p.equals(ownPkg)&&(installed==null||installed.contains(p)))out.add(p);
    return new ArrayList<>(out);
  }
  // units, said plainly: we count in binary units and label them
  // honestly (KiB/MiB/GiB = steps of 1024). Phones are marketed in decimal
  // GB, so a "256 GB" phone measures about 238 GiB before the system
  // reserves its share; the UI shows measured and nominal side by side.
  public static String fmtBytes(long b){
    if(b<0)return "—"; if(b<1024)return b+" B";
    String[]u={"KiB","MiB","GiB","TiB"};double v=b;int i=-1;
    while(v>=1024&&i<3){v/=1024;i++;}
    return String.format(Locale.US,v>=100?"%.0f %s":"%.1f %s",v,u[i]);
  }
  public static String fmtGb(long b){return String.format(Locale.US,"%.1f GiB",b/1073741824.0);}
  // Nominal (marketed) capacity, approximate: the smallest standard size
  // that can contain the measured bytes. Storage is marketed in decimal
  // GB; RAM sizes are binary. Returns 0 when nothing was measured.
  public static int nominalStorageGb(long measuredBytes){
    if(measuredBytes<=0)return 0;
    double decimalGb=measuredBytes/1.0e9;
    int[] sizes={8,16,32,64,128,256,512,1024,2048};
    for(int s:sizes)if(decimalGb<=s*1.005)return s;
    return (int)Math.round(decimalGb);
  }
  public static int nominalRamGb(long measuredBytes){
    if(measuredBytes<=0)return 0;
    double gib=measuredBytes/1073741824.0;
    int[] sizes={1,2,3,4,6,8,12,16,18,24,32};
    for(int s:sizes)if(gib<=s*1.01)return s;
    return (int)Math.round(gib);
  }
  // ---- v1.7 today's usage, split honestly: Wi-Fi and mobile are
  // different counters in NetworkStats and are never merged silently. ----
  public static final class UsageSplit{
    public long wifiRx=-1,wifiTx=-1,mobileRx=-1,mobileTx=-1;
    public boolean hasWifi(){return wifiRx>=0||wifiTx>=0;}
    public boolean hasMobile(){return mobileRx>=0||mobileTx>=0;}
    public long wifi(){return Math.max(0,wifiRx)+Math.max(0,wifiTx);}
    public long mobile(){return Math.max(0,mobileRx)+Math.max(0,mobileTx);}
    public long total(){return wifi()+mobile();}
    // ConnectivityManager.TYPE_MOBILE=0, TYPE_WIFI=1.
    public void add(int type,long rx,long tx){
      if(type==1){wifiRx=Math.max(0,wifiRx)+Math.max(0,rx);wifiTx=Math.max(0,wifiTx)+Math.max(0,tx);}
      else if(type==0){mobileRx=Math.max(0,mobileRx)+Math.max(0,rx);mobileTx=Math.max(0,mobileTx)+Math.max(0,tx);}
    }
  }
  // Fraction 0..1 for live rings/bars; unknown reads as 0.
  public static float fractionOf(long part,long total){
    if(total<=0||part<=0)return 0f;
    return (float)Math.max(0,Math.min(1,part/(double)total));
  }
  public static float tempFraction(double tempC){
    if(tempC<=0)return 0f;
    return (float)Math.max(0,Math.min(1,tempC/50.0));
  }
  // ---- v1.7 background choice (pure) ----
  public static final String[] BG_CHOICES=
    {"default","midnight","ocean","violet","forest","sunset","sand","sky","rose","photo"};
  public static String validBgChoice(String id){
    if(id!=null)for(String b:BG_CHOICES)if(b.equals(id.trim()))return b;
    return "default";
  }
  public static boolean bgIsLight(String id){
    String b=validBgChoice(id);
    return b.equals("sand")||b.equals("sky")||b.equals("rose");
  }
  public static int clampPercent(int v){return Math.max(0,Math.min(100,v));}
  // What a backup may carry: the choice name only. A personal photo is
  // never copied into a backup file; restoring "photo" asks to re-pick.
  public static String bgBackupValue(String id){return validBgChoice(id);}
  // ---- v1.7 drawn-icon kind per system shortcut (pure mapping) ----
  public static String iconKindForShortcut(String id){
    if(id==null)return "info";
    switch(id){
      case "permissionManager":case "security":return "shield";
      case "usageAccess":case "appUsage":return "clock";
      case "overlay":return "layers";
      case "writeSettings":return "edit";
      case "unknownSources":return "download";
      case "notificationAccess":case "notifications":return "bell";
      case "dnd":return "moon";
      case "accessibility":return "access";
      case "deviceAdmin":return "admin";
      case "allFiles":return "folder";
      case "batteryOpt":case "batteryUsage":case "batterySaver":return "battery";
      case "exactAlarm":case "dateTime":return "alarm";
      case "dataUsage":return "chart";
      case "dataSaver":return "data";
      case "storage":return "storage";
      case "apps":case "defaultApps":return "apps";
      case "wifi":return "wifi";
      case "bluetooth":return "bluetooth";
      case "mobileNetwork":case "apn":return "signal";
      case "hotspot":return "hotspot";
      case "airplane":return "plane";
      case "vpn":return "lock";
      case "privateDns":return "globe";
      case "nfc":return "nfc";
      case "location":return "pin";
      case "cast":return "cast";
      case "about":return "info";
      case "systemUpdate":return "refresh";
      case "developer":return "code";
      case "locale":return "language";
      case "inputMethod":return "keyboard";
      case "backupReset":return "backup";
      case "accounts":return "person";
      case "privacy":return "eye";
      case "display":return "display";
      case "sound":return "sound";
      case "homeApp":return "home";
      default:return "info";
    }
  }
  public static int clampScore(double v){return (int)Math.max(0,Math.min(100,Math.round(v)));}
  // ---- Evaluation: documented formulas from measured inputs only ----
  public static final class EvalIn{
    public int cores; public double maxGhz,ramGb,storageGb,storageFreePct,displayInchApprox;
    public int widthPx,heightPx,refreshHz,dpi,androidApi,batteryHealth; // health: 2=good,3=overheat,4=dead,5=overvoltage,6=failure,7=cold,1=unknown
    public double batteryTempC,batteryCapacityMah,cameraMp; public int cameraCount,networkGen; public int signalDbm; // 0=unknown
    public boolean hasFlash;
  }
  public static final class EvalOut{public int performance,display,battery,camera,connectivity,value,overall;}
  public static EvalOut evaluate(EvalIn in){
    EvalOut o=new EvalOut();
    double cpu=Math.min(40,in.cores*3.0+Math.max(0,in.maxGhz-1.0)*14); // cores+clock up to 40
    double ram=Math.min(30,in.ramGb*3.2);                              // 8GB≈26, 12GB+ caps
    double sto=Math.min(15,in.storageGb/256.0*15)* (0.5+0.5*Math.max(0,Math.min(100,in.storageFreePct))/100.0);
    double os=Math.max(0,Math.min(15,(in.androidApi-24)*1.6));
    o.performance=clampScore(cpu+ram+sto+os);
    double res=Math.min(45,(in.widthPx*(double)in.heightPx)/(1080.0*2400)*45);
    double ref=Math.min(35,Math.max(0,(in.refreshHz-50))*0.9);
    double den=Math.min(20,in.dpi/480.0*20);
    o.display=clampScore(res+ref+den);
    double cap=in.batteryCapacityMah>0?Math.min(55,in.batteryCapacityMah/6000.0*55):30; // unknown -> neutral 30/55
    double health=in.batteryHealth==2?30:(in.batteryHealth==1?18:5);
    double temp=in.batteryTempC<=0?8:(in.batteryTempC<38?15:(in.batteryTempC<43?9:3));
    o.battery=clampScore(cap+health+temp);
    double mp=in.cameraMp>0?Math.min(60,18+Math.log(in.cameraMp)/Math.log(2)*9):25;
    o.camera=clampScore(mp+Math.min(25,in.cameraCount*8)+(in.hasFlash?15:0));
    double gen=in.networkGen>=5?55:(in.networkGen==4?45:(in.networkGen==3?28:(in.networkGen==2?14:20)));
    double sig=in.signalDbm==0?20:Math.max(0,Math.min(45,(in.signalDbm+120)*0.9));
    o.connectivity=clampScore(gen+sig);
    o.value=clampScore(o.performance*0.4+o.display*0.25+Math.min(100,in.storageGb/256.0*100)*0.2+Math.min(100,in.ramGb/12.0*100)*0.15);
    o.overall=clampScore(o.performance*0.28+o.display*0.18+o.battery*0.18+o.camera*0.12+o.connectivity*0.14+o.value*0.10);
    return o;
  }
  public static String chipName(String socModel,String hardware){
    String s=((socModel==null?"":socModel)+" "+(hardware==null?"":hardware)).toLowerCase(Locale.ROOT);
    if(s.contains("mt6789"))return "MediaTek Helio G99 (MT6789)";
    if(s.contains("mt6768")||s.contains("mt6769"))return "MediaTek Helio G85 ("+(s.contains("mt6769")?"MT6769":"MT6768")+")";
    if(s.contains("mt6877"))return "MediaTek Dimensity 900 (MT6877)";
    if(s.contains("mt6893"))return "MediaTek Dimensity 1200 (MT6893)";
    if(s.contains("sm8450"))return "Snapdragon 8 Gen 1 (SM8450)";
    if(s.contains("sm8550"))return "Snapdragon 8 Gen 2 (SM8550)";
    if(s.contains("sm8650"))return "Snapdragon 8 Gen 3 (SM8650)";
    if(s.contains("sm7325"))return "Snapdragon 778G (SM7325)";
    if(s.contains("sm6225"))return "Snapdragon 680 (SM6225)";
    String raw=socModel!=null&&!socModel.isEmpty()&&!socModel.equalsIgnoreCase("unknown")?socModel:hardware;
    return raw==null||raw.isEmpty()?"—":raw;
  }
  // Category source honesty: official ApplicationInfo.category vs our inference.
  public static boolean isCategoryInferred(String pkg,int androidCategory,boolean system){
    if(SOCIAL.contains(pkg)||MEDIA.contains(pkg)||pkg.contains("telegram"))return true;
    if(androidCategory>=0&&androidCategory<=8)return false;
    return !system; // "system" comes from the real FLAG_SYSTEM; "other" is a guess bucket
  }
  public static boolean chipIsMapped(String socModel,String hardware){
    String s=((socModel==null?"":socModel)+" "+(hardware==null?"":hardware)).toLowerCase(Locale.ROOT);
    String[] known={"mt6789","mt6768","mt6769","mt6877","mt6893","sm8450","sm8550","sm8650","sm7325","sm6225"};
    for(String k:known)if(s.contains(k))return true;
    return false;
  }
  // ---- v1.4 system catalog: honest names = the section actually opened ----
  // Card name is the destination's real name; description says what the user
  // will find/change there. Misleading v1.3 cards (animation speed, cellular
  // always-on, Wi-Fi scanning) are merged into Developer options / Location.
  // Every chain ends at general Settings; if a fallback opens instead of the
  // named section, the UI banner announces the place actually opened.
  public static final class Shortcut{
    public final String id,group,glyph,titleAr,titleEn,descAr,descEn,keywords;
    public final int color; public final String[] actions;
    public Shortcut(String id,String group,String glyph,int color,
        String titleAr,String titleEn,String descAr,String descEn,String keywords,String[] actions){
      this.id=id;this.group=group;this.glyph=glyph;this.color=color;
      this.titleAr=titleAr;this.titleEn=titleEn;this.descAr=descAr;this.descEn=descEn;
      this.keywords=keywords;this.actions=actions;
    }
    public String title(boolean ar){return ar?titleAr:titleEn;}
    public String desc(boolean ar){return ar?descAr:descEn;}
  }
  public static final String ACTION_GENERAL_SETTINGS="android.settings.SETTINGS";
  static final int C_CY=0xFF38E1FF,C_GN=0xFF2EE59D,C_AM=0xFFFFC24B,C_PU=0xFFB18CFF,C_MUT=0xFF9DB4CC,C_LI=0xFFB6F09C;
  static void addS(List<Shortcut> out,String id,String group,String glyph,int color,
      String tAr,String tEn,String dAr,String dEn,String kw,String... actions){
    String[] chain=Arrays.copyOf(actions,actions.length+1);
    chain[actions.length]=ACTION_GENERAL_SETTINGS;
    out.add(new Shortcut(id,group,glyph,color,tAr,tEn,dAr,dEn,kw,chain));
  }
  public static String groupName(String group,boolean ar){
    switch(group){
      case "permissions":return ar?"الصلاحيات والوصول":"Permissions & access";
      case "usage":return ar?"الاستخدام والتخزين":"Usage & storage";
      case "networks":return ar?"الشبكات والاتصال":"Networks & connectivity";
      case "system":return ar?"النظام والجهاز":"System & device";
      case "fav":return ar?"المفضلة":"Favourites";
      case "recent":return ar?"آخر ما فتحته":"Recently opened";
      default:return ar?"الكل":"All";
    }
  }
  public static List<Shortcut> systemShortcuts(){
    List<Shortcut> out=new ArrayList<>();
    // ---- الصلاحيات والوصول ----
    addS(out,"permissionManager","permissions","⛨",C_GN,"مدير الأذونات","Permission manager",
      "من يصل إلى الكاميرا والمايك والموقع وجهات الاتصال","Who can use camera, mic, location and contacts",
      "اذونات صلاحيات كاميرا مايك موقع permissions privacy",
      "android.permission.action.MANAGE_PERMISSIONS","android.settings.PRIVACY_SETTINGS");
    addS(out,"usageAccess","permissions","◑",C_AM,"وصول الاستخدام","Usage access",
      "التطبيقات المسموح لها بمعرفة استخدامك للتطبيقات","Apps allowed to see your app usage",
      "استخدام وصول usage access",
      "android.settings.USAGE_ACCESS_SETTINGS");
    addS(out,"overlay","permissions","▣",C_PU,"العرض فوق التطبيقات","Display over other apps",
      "النوافذ العائمة والفقاعات فوق الشاشات","Floating windows and bubbles over other screens",
      "عائم فوق overlay floating",
      "android.settings.action.MANAGE_OVERLAY_PERMISSION","android.settings.MANAGE_APPLICATIONS_SETTINGS");
    addS(out,"writeSettings","permissions","✎",C_CY,"تعديل إعدادات النظام","Modify system settings",
      "التطبيقات المسموح لها بتغيير سطوع الشاشة ونحوها","Apps allowed to change brightness and similar settings",
      "تعديل كتابة write settings brightness",
      "android.settings.action.MANAGE_WRITE_SETTINGS","android.settings.MANAGE_APPLICATIONS_SETTINGS");
    addS(out,"unknownSources","permissions","⬇",C_AM,"تثبيت التطبيقات غير المعروفة","Install unknown apps",
      "من يثبّت ملفات APK من خارج المتجر","Who can install APK files from outside the store",
      "تثبيت مصادر غير معروفة apk install unknown",
      "android.settings.MANAGE_UNKNOWN_APP_SOURCES","android.settings.SECURITY_SETTINGS");
    addS(out,"notificationAccess","permissions","◔",C_CY,"الوصول للإشعارات","Notification access",
      "التطبيقات التي تقرأ إشعاراتك وترد عليها","Apps that read and reply to your notifications",
      "اشعارات وصول notification listener",
      "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS","android.settings.NOTIFICATION_SETTINGS");
    addS(out,"dnd","permissions","☾",C_PU,"عدم الإزعاج","Do Not Disturb",
      "إسكات المكالمات والإشعارات بجدولة واستثناءات","Silence calls and alerts with schedules and exceptions",
      "ازعاج صامت dnd zen silent",
      "android.settings.ZEN_MODE_PRIORITY_SETTINGS","android.settings.NOTIFICATION_POLICY_ACCESS_SETTINGS","android.settings.NOTIFICATION_SETTINGS");
    addS(out,"accessibility","permissions","♿",C_GN,"إمكانية الوصول","Accessibility",
      "خدمات المساعدة والتحكم بالشاشة واللمس","Assistive services, screen and touch control",
      "وصول مساعدة accessibility",
      "android.settings.ACCESSIBILITY_SETTINGS");
    addS(out,"deviceAdmin","permissions","⬢",C_AM,"مسؤولو الجهاز","Device admin apps",
      "التطبيقات ذات صلاحية إدارة الجهاز وقفله","Apps with device-admin power to lock the phone",
      "مسؤول ادمن admin",
      "android.settings.DEVICE_ADMIN_SETTINGS","android.settings.SECURITY_SETTINGS");
    addS(out,"allFiles","permissions","▤",C_PU,"الوصول لكل الملفات","All files access",
      "التطبيقات التي تدير كل ملفات التخزين","Apps that manage all storage files",
      "ملفات تخزين files storage",
      "android.settings.MANAGE_ALL_FILES_ACCESS_PERMISSION","android.settings.PRIVACY_SETTINGS");
    addS(out,"batteryOpt","permissions","▰",C_GN,"تجاهل تحسين البطارية","Ignore battery optimisation",
      "تطبيقات تعمل بالخلفية دون تقييد البطارية","Apps allowed to run in background unrestricted",
      "بطارية خلفية optimization background",
      "android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS","android.settings.BATTERY_SAVER_SETTINGS");
    addS(out,"exactAlarm","permissions","⏰",C_CY,"المنبهات والتذكيرات","Alarms & reminders",
      "التطبيقات المسموح لها بمنبهات دقيقة بالوقت","Apps allowed to set exact-time alarms",
      "منبه تذكير alarm reminder",
      "android.settings.REQUEST_SCHEDULE_EXACT_ALARM","android.settings.MANAGE_APPLICATIONS_SETTINGS");
    // ---- الاستخدام والتخزين ----
    addS(out,"dataUsage","usage","▥",C_CY,"استخدام البيانات","Data usage",
      "استهلاك كل تطبيق وحدّ البيانات الشهري","Per-app data use and monthly data limit",
      "بيانات استهلاك data usage",
      "android.settings.DATA_USAGE_SETTINGS","android.settings.WIRELESS_SETTINGS");
    addS(out,"dataSaver","usage","◐",C_GN,"موفّر البيانات","Data Saver",
      "تقليل بيانات الخلفية واستثناء تطبيقات منه","Reduce background data, with app exceptions",
      "توفير بيانات saver background",
      "android.settings.DATA_SAVER_SETTINGS","android.settings.DATA_USAGE_SETTINGS");
    addS(out,"batteryUsage","usage","▰",C_LI,"استخدام البطارية","Battery usage",
      "ما الذي يستهلك بطاريتك منذ آخر شحن","What drained your battery since last charge",
      "بطارية استهلاك battery usage",
      "android.intent.action.POWER_USAGE_SUMMARY","android.settings.BATTERY_SAVER_SETTINGS");
    addS(out,"batterySaver","usage","◍",C_GN,"توفير البطارية","Battery saver",
      "وضع توفير الطاقة وجدولته التلقائية","Power saving mode and its automatic schedule",
      "توفير بطارية saver power",
      "android.settings.BATTERY_SAVER_SETTINGS");
    addS(out,"storage","usage","▤",C_PU,"التخزين","Storage",
      "مساحة هاتفك هنا داخل التطبيق، وما يملؤها","Your phone space here in the app, and what fills it",
      "تخزين مساحة storage space",
      "android.settings.INTERNAL_STORAGE_SETTINGS","android.settings.MANAGE_ALL_APPLICATIONS_SETTINGS");
    addS(out,"apps","usage","▦",C_CY,"التطبيقات","Apps",
      "كل التطبيقات: إيقاف وحذف ومسح بيانات","All apps: force stop, uninstall, clear data",
      "تطبيقات حذف apps uninstall",
      "android.settings.MANAGE_ALL_APPLICATIONS_SETTINGS","android.settings.APPLICATION_SETTINGS");
    addS(out,"appUsage","usage","◷",C_AM,"وقت الشاشة واستخدام التطبيقات","Screen time & app usage",
      "كم قضيت في كل تطبيق اليوم","How long you spent in each app today",
      "وقت شاشة استخدام screen time wellbeing",
      "android.settings.action.APP_USAGE_SETTINGS","android.settings.USAGE_ACCESS_SETTINGS");
    // ---- الشبكات والاتصال ----
    addS(out,"wifi","networks","≋",C_CY,"Wi-Fi","Wi-Fi",
      "الشبكات المحفوظة والاتصال بشبكة جديدة","Saved networks and joining a new network",
      "واي فاي شبكة wifi",
      "android.settings.WIFI_SETTINGS","android.settings.WIRELESS_SETTINGS");
    addS(out,"bluetooth","networks","ᛒ",C_PU,"Bluetooth","Bluetooth",
      "إقران السماعات والساعات والأجهزة","Pair earbuds, watches and other devices",
      "بلوتوث اقران bluetooth pair",
      "android.settings.BLUETOOTH_SETTINGS","android.settings.WIRELESS_SETTINGS");
    addS(out,"mobileNetwork","networks","⌁",C_CY,"شبكة الجوال وSIM","Mobile network & SIM",
      "المشغل ونوع الشبكة والتجوال وبيانات الجوال","Operator, network type, roaming and mobile data",
      "جوال شريحة مشغل sim mobile operator",
      "android.settings.NETWORK_OPERATOR_SETTINGS","android.settings.DATA_ROAMING_SETTINGS","android.settings.WIRELESS_SETTINGS");
    addS(out,"hotspot","networks","◎",C_GN,"نقطة الاتصال والمشاركة","Hotspot & tethering",
      "مشاركة إنترنت هاتفك عبر Wi-Fi أو USB","Share your phone internet over Wi-Fi or USB",
      "نقطة اتصال مشاركة hotspot tethering",
      "android.settings.TETHER_SETTINGS","android.settings.WIRELESS_SETTINGS");
    addS(out,"airplane","networks","✈",C_AM,"وضع الطيران","Airplane mode",
      "قطع كل الاتصالات اللاسلكية دفعة واحدة","Cut all wireless connections at once",
      "طيران airplane flight",
      "android.settings.AIRPLANE_MODE_SETTINGS","android.settings.WIRELESS_SETTINGS");
    addS(out,"vpn","networks","⬢",C_AM,"VPN","VPN",
      "شبكات VPN المثبتة وتشغيلها الدائم","Installed VPNs and always-on settings",
      "vpn شبكة خاصة",
      "android.settings.VPN_SETTINGS","android.settings.WIRELESS_SETTINGS");
    addS(out,"privateDns","networks","⛨",C_GN,"DNS الخاص","Private DNS",
      "الاتصال الخاص المشفر لأسماء المواقع","Encrypted private connection for site names",
      "dns خاص private",
      "android.settings.PRIVATE_DNS_SETTINGS","android.settings.WIRELESS_SETTINGS");
    addS(out,"nfc","networks","≋",C_PU,"NFC والدفع باللمس","NFC & tap to pay",
      "الدفع والمشاركة بلمس الهاتف","Pay and share by tapping the phone",
      "nfc دفع لمس pay",
      "android.settings.NFC_SETTINGS","android.settings.NFC_PAYMENT_SETTINGS","android.settings.WIRELESS_SETTINGS");
    addS(out,"location","networks","⌖",C_AM,"الموقع","Location",
      "خدمات الموقع ومفاتيح فحص Wi-Fi وBluetooth","Location services and Wi-Fi/Bluetooth scanning toggles",
      "موقع فحص location scanning gps",
      "android.settings.LOCATION_SOURCE_SETTINGS");
    addS(out,"apn","networks","⌘",C_CY,"أسماء نقاط الوصول APN","Access point names (APN)",
      "إعدادات إنترنت المشغل اليدوية","Manual carrier internet settings",
      "apn مشغل انترنت",
      "android.settings.APN_SETTINGS","android.settings.NETWORK_OPERATOR_SETTINGS");
    addS(out,"cast","networks","▭",C_PU,"الإرسال لشاشة","Cast to screen",
      "عرض شاشة هاتفك على تلفاز أو شاشة","Mirror your phone to a TV or display",
      "ارسال شاشة تلفاز cast mirror",
      "android.settings.CAST_SETTINGS","android.settings.DISPLAY_SETTINGS");
    // ---- النظام والجهاز ----
    addS(out,"about","system","ⓘ",C_MUT,"حول الهاتف","About phone",
      "الطراز وإصدار النظام ورقم البناء","Model, system version and build number",
      "حول هاتف about model build",
      "android.settings.DEVICE_INFO_SETTINGS");
    addS(out,"systemUpdate","system","↻",C_GN,"تحديث النظام","System update",
      "فحص وتنزيل تحديثات النظام الرسمية","Check and download official system updates",
      "تحديث نظام update ota",
      "android.settings.SYSTEM_UPDATE_SETTINGS","android.settings.DEVICE_INFO_SETTINGS");
    addS(out,"developer","system","⚙",C_PU,"خيارات المطور","Developer options",
      "سرعة الحركات وبيانات الجوال الدائمة وتصحيح USB","Animation scales, cellular always-on, USB debugging",
      "مطور حركات سرعة usb developer animation",
      "android.settings.APPLICATION_DEVELOPMENT_SETTINGS","android.settings.DEVICE_INFO_SETTINGS");
    addS(out,"locale","system","🌐",C_CY,"اللغة والمنطقة","Language & region",
      "لغة الهاتف والمنطقة وتنسيق الأرقام","Phone language, region and number formats",
      "لغة منطقة language locale",
      "android.settings.LOCALE_SETTINGS");
    addS(out,"inputMethod","system","⌨",C_AM,"لوحة المفاتيح والإدخال","Keyboard & input",
      "لوحات المفاتيح والكتابة الصوتية والإملاء","Keyboards, voice typing and dictation",
      "كيبورد لوحة مفاتيح keyboard input",
      "android.settings.INPUT_METHOD_SETTINGS");
    addS(out,"dateTime","system","◷",C_CY,"التاريخ والوقت","Date & time",
      "الوقت التلقائي والمنطقة الزمنية والتنسيق","Automatic time, time zone and formats",
      "تاريخ وقت ساعة date time",
      "android.settings.DATE_SETTINGS");
    addS(out,"backupReset","system","↺",C_AM,"النسخ الاحتياطي وإعادة التعيين","Backup & reset",
      "فيه النسخ الاحتياطي وخيارات إعادة التعيين — انتبه قبل اختيار مسح البيانات","Backup and reset options — take care before choosing to erase data",
      "نسخ احتياطي اعادة تعيين ضبط مصنع backup reset factory",
      "android.settings.BACKUP_AND_RESET_SETTINGS","android.settings.PRIVACY_SETTINGS");
    addS(out,"accounts","system","◎",C_CY,"الحسابات والمزامنة","Accounts & sync",
      "حساباتك وما تتم مزامنته منها","Your accounts and what syncs from them",
      "حسابات مزامنة accounts sync",
      "android.settings.SYNC_SETTINGS");
    addS(out,"security","system","⛨",C_GN,"الأمان","Security",
      "قفل الشاشة والبصمة والتشفير","Screen lock, fingerprint and encryption",
      "امان قفل بصمة security lock fingerprint",
      "android.settings.SECURITY_SETTINGS");
    addS(out,"privacy","system","◑",C_PU,"الخصوصية","Privacy",
      "أذونات التطبيقات وسجل الوصول والبيانات","App permissions, access history and data",
      "خصوصية privacy",
      "android.settings.PRIVACY_SETTINGS","android.settings.SECURITY_SETTINGS");
    addS(out,"display","system","▭",C_AM,"الشاشة","Display",
      "السطوع والتردد والوضع الليلي ومهلة الإطفاء","Brightness, refresh rate, dark theme, screen timeout",
      "شاشة سطوع display brightness",
      "android.settings.DISPLAY_SETTINGS");
    addS(out,"sound","system","♪",C_CY,"الصوت والاهتزاز","Sound & vibration",
      "مستويات الصوت والنغمات والاهتزاز","Volumes, ringtones and vibration",
      "صوت اهتزاز نغمة sound vibration",
      "android.settings.SOUND_SETTINGS");
    addS(out,"notifications","system","◔",C_AM,"الإشعارات","Notifications",
      "إشعارات كل تطبيق وتاريخها والفقاعات","Every app's notifications, history and bubbles",
      "اشعارات notifications",
      "android.settings.ALL_APPS_NOTIFICATION_SETTINGS","android.settings.NOTIFICATION_SETTINGS");
    addS(out,"homeApp","system","⌂",C_GN,"الشاشة الرئيسية الافتراضية","Default home app",
      "اختيار اللانشر الذي يفتح بزر الرئيسية","Choose the launcher the Home button opens",
      "لانشر رئيسية home launcher",
      "android.settings.HOME_SETTINGS","android.settings.MANAGE_DEFAULT_APPS_SETTINGS");
    addS(out,"defaultApps","system","▦",C_CY,"التطبيقات الافتراضية","Default apps",
      "المتصفح والهاتف والرسائل الافتراضية","Default browser, phone and messaging apps",
      "افتراضي متصفح default browser",
      "android.settings.MANAGE_DEFAULT_APPS_SETTINGS","android.settings.APPLICATION_SETTINGS");
    return out;
  }
  public static Shortcut shortcut(String id){
    if(id==null)return null;
    for(Shortcut sc:systemShortcuts())if(sc.id.equals(id))return sc;
    return null;
  }
  // Human name of the place an action opens, for honest fallback banners.
  public static String actionLabel(String action,boolean ar){
    if(action==null)return ar?"الإعدادات العامة":"general Settings";
    switch(action){
      case ACTION_GENERAL_SETTINGS:return ar?"الإعدادات العامة":"general Settings";
      case "android.settings.PRIVACY_SETTINGS":return ar?"الخصوصية":"Privacy";
      case "android.settings.SECURITY_SETTINGS":return ar?"الأمان":"Security";
      case "android.settings.WIRELESS_SETTINGS":return ar?"الشبكة والإنترنت":"Network & internet";
      case "android.settings.DEVICE_INFO_SETTINGS":return ar?"حول الهاتف":"About phone";
      case "android.settings.DATA_USAGE_SETTINGS":return ar?"استخدام البيانات":"Data usage";
      case "android.settings.MANAGE_APPLICATIONS_SETTINGS":
      case "android.settings.MANAGE_ALL_APPLICATIONS_SETTINGS":return ar?"التطبيقات":"Apps";
      case "android.settings.NOTIFICATION_SETTINGS":return ar?"الإشعارات":"Notifications";
      case "android.settings.BATTERY_SAVER_SETTINGS":return ar?"توفير البطارية":"Battery saver";
      case "android.settings.USAGE_ACCESS_SETTINGS":return ar?"وصول الاستخدام":"Usage access";
      case "android.settings.NETWORK_OPERATOR_SETTINGS":return ar?"شبكة الجوال وSIM":"Mobile network & SIM";
      case "android.settings.DISPLAY_SETTINGS":return ar?"الشاشة":"Display";
      case "android.settings.APPLICATION_SETTINGS":return ar?"التطبيقات":"Apps";
      case "android.settings.NFC_PAYMENT_SETTINGS":return ar?"الدفع باللمس":"Tap to pay";
      case "android.settings.MANAGE_DEFAULT_APPS_SETTINGS":return ar?"التطبيقات الافتراضية":"Default apps";
      default:return ar?"قسم آخر في الإعدادات":"another Settings section";
    }
  }
  // First action the device can actually open, or null when none resolves.
  public static String firstResolvable(String[] actions,Set<String> resolvable){
    if(actions==null||resolvable==null)return null;
    for(String a:actions)if(a!=null&&resolvable.contains(a))return a;
    return null;
  }
  public static boolean isGeneralFallback(String action){
    return ACTION_GENERAL_SETTINGS.equals(action);
  }
  // ---- v1.4 search / filter / favourites / recent (pure) ----
  public static String normalizeSearch(String s){
    if(s==null)return "";
    StringBuilder b=new StringBuilder();
    for(char c:s.toLowerCase(Locale.ROOT).toCharArray()){
      if(c=='ً'||c=='ٌ'||c=='ٍ'||c=='َ'||c=='ُ'||c=='ِ'||c=='ّ'||c=='ْ'||c=='ـ')continue;
      if(c=='إ'||c=='أ'||c=='آ')c='ا';
      else if(c=='ة')c='ه';
      else if(c=='ى'||c=='ئ')c='ي';
      else if(c=='ؤ')c='و';
      b.append(c);
    }
    return b.toString().trim();
  }
  public static List<Shortcut> filterShortcuts(List<Shortcut> in,String query,String group,
      Set<String> favIds,List<String> recentIds){
    String q=normalizeSearch(query);
    List<Shortcut> out=new ArrayList<>();
    if(group!=null&&group.equals("recent")&&recentIds!=null&&q.isEmpty()){
      for(String id:recentIds)for(Shortcut sc:in)if(sc.id.equals(id))out.add(sc);
      return out;
    }
    for(Shortcut sc:in){
      if(group!=null&&!group.equals("all")){
        if(group.equals("fav")){if(favIds==null||!favIds.contains(sc.id))continue;}
        else if(group.equals("recent")){if(recentIds==null||!recentIds.contains(sc.id))continue;}
        else if(!sc.group.equals(group))continue;
      }
      if(!q.isEmpty()){
        String hay=normalizeSearch(sc.titleAr+" "+sc.titleEn+" "+sc.descAr+" "+sc.descEn
          +" "+sc.keywords+" "+sc.id+" "+groupName(sc.group,true)+" "+groupName(sc.group,false));
        boolean allWords=true;
        for(String w:q.split("\\s+"))if(!w.isEmpty()&&!hay.contains(w)){allWords=false;break;}
        if(!allWords)continue;
      }
      out.add(sc);
    }
    return out;
  }
  public static Set<String> toggleFavourite(Set<String> favs,String id){
    Set<String> out=new HashSet<>();
    if(favs!=null)out.addAll(favs);
    if(id!=null){if(out.contains(id))out.remove(id);else out.add(id);}
    return out;
  }
  public static List<String> pushRecent(List<String> recent,String id,int max){
    List<String> out=new ArrayList<>();
    if(id!=null&&!id.isEmpty())out.add(id);
    if(recent!=null)for(String r:recent)
      if(r!=null&&!r.equals(id)&&out.size()<Math.max(1,max))out.add(r);
    return out;
  }
  public static List<String> parseIdList(String csv){
    List<String> out=new ArrayList<>();
    if(csv==null)return out;
    for(String p:csv.split(",")){String t=p.trim();if(!t.isEmpty()&&!out.contains(t))out.add(t);}
    return out;
  }
  public static String joinIdList(List<String> ids){
    StringBuilder b=new StringBuilder();
    if(ids!=null)for(String id:ids){if(b.length()>0)b.append(',');b.append(id);}
    return b.toString();
  }
  // ---- v1.5 storage screen (pure) ----
  // Percent of total, clamped 0..100; unknown total reads as 0.
  public static int storagePct(long part,long total){
    if(total<=0||part<=0)return 0;
    return (int)Math.max(0,Math.min(100,Math.round(part*100.0/total)));
  }
  // Remainder of used space after the named categories; unknown (-1)
  // categories count as 0 and the result never goes negative.
  public static long storageOther(long used,long apps,long images,long video,long audio){
    long known=Math.max(0,apps)+Math.max(0,images)+Math.max(0,video)+Math.max(0,audio);
    return Math.max(0,used-known);
  }
  // ---- v1.3 scroll preservation (pure) ----
  public static int clampScroll(int saved,int maxScroll){
    if(saved<0)return 0;
    if(maxScroll>=0&&saved>maxScroll)return maxScroll;
    return saved;
  }
  public static int clampIndex(int saved,int count){
    if(count<=0||saved<0)return 0;
    return Math.min(saved,count-1);
  }
  // ---- v1.2 crash hardening: pure, JVM-tested ----
  // Run a builder in isolation: a failure becomes the fallback value, never a crash.
  public static <T> T isolate(Supplier<T> build,Function<Throwable,T> fallback){
    try{return build.get();}
    catch(Throwable e){return fallback.apply(e);}
  }
  public static String sectionName(int tab,int deviceSection,String busyTool){
    String s;
    switch(tab){
      case 1:s="data";break;
      case 2:s="system";break;
      case 3:s="device/"+(deviceSection==0?"software":deviceSection==1?"hardware":"evaluation");break;
      default:s="home";
    }
    if(busyTool!=null&&!busyTool.isEmpty())s+=" (action="+busyTool+")";
    return s;
  }
  public static String stackTraceString(Throwable e){
    if(e==null)return "(no throwable)";
    StringWriter sw=new StringWriter();PrintWriter pw=new PrintWriter(sw);
    e.printStackTrace(pw);pw.flush();
    return sw.toString().trim();
  }
  // Copyable crash report shown on next launch. Capped so prefs/clipboard stay sane.
  public static String crashReport(String when,String section,String stack){
    String w=(when==null||when.isEmpty())?"unknown time":when;
    String sec=(section==null||section.isEmpty())?"unknown section":section;
    String st=(stack==null||stack.isEmpty())?"(no stack trace)":stack.trim();
    if(st.length()>6000)st=st.substring(0,6000)+"\n…(truncated)";
    return "My Phone crash report\nTime: "+w+"\nSection: "+sec+"\n---\n"+st;
  }

  // ---- v1.9 info rows: a long value must stack under its label ----
  // True when label+value cannot share one row without squeezing the
  // label (Arabic or English, any of the three font sizes). Long
  // unbroken tokens (baseband/build strings) always stack.
  public static boolean longInfoValue(String label,String value){
    String v=value==null?"":value.trim();
    String l=label==null?"":label.trim();
    if(v.length()>30)return true;
    if(l.length()+v.length()>46)return true;
    for(String tok:v.split("\\s+"))if(tok.length()>22)return true;
    return false;
  }
}
