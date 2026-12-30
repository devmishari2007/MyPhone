import com.defha.waffirha.core.Logic;import com.defha.waffirha.core.RuleLogic;import java.util.*;import java.io.*;import java.nio.file.*;import java.util.regex.*;
public class LogicTest{
  static int n=0;
  static void ok(boolean c,String m){n++;if(!c)throw new AssertionError(m);}
  public static void main(String[] a){
    // categorization: reference flaw (all Social) must not recur
    ok(Logic.categorize("com.whatsapp",-1,false).equals("social"),"whatsapp social");
    ok(Logic.categorize("org.telegram.messenger",-1,false).equals("social"),"telegram social");
    ok(Logic.categorize("com.google.android.youtube",-1,false).equals("media"),"youtube media");
    ok(Logic.categorize("com.example.game",0,false).equals("games"),"game cat");
    ok(Logic.categorize("com.example.bank",7,false).equals("productivity"),"prod cat");
    ok(Logic.categorize("com.android.settings",-1,true).equals("system"),"settings system");
    ok(Logic.categorize("com.example.misc",-1,false).equals("other"),"misc other");
    ok(Logic.isCritical("com.android.settings"),"settings critical");
    ok(!Logic.isCritical("com.whatsapp"),"whatsapp not critical");
    // filter/sort/select
    long now=100000000000L;
    Logic.AppItem a1=new Logic.AppItem("com.a","Alpha","media",false);a1.lastUsed=now-1000;a1.usage=500;
    Logic.AppItem a2=new Logic.AppItem("com.b","Beta","social",false);a2.blocked=true;a2.usage=9000;
    Logic.AppItem a3=new Logic.AppItem("com.c","Gamma","system",true);
    List<Logic.AppItem> all=Arrays.asList(a1,a2,a3);
    ok(Logic.filter(all,"","blocked",now).size()==1,"filter blocked");
    ok(Logic.filter(all,"alp","all",now).size()==1,"search");
    ok(Logic.filter(all,"","active",now).size()==1,"filter active");
    ok(Logic.filter(all,"","system",now).size()==1,"filter system");
    ok(Logic.filter(all,"","media",now).size()==1,"filter media");
    List<Logic.AppItem> s=new ArrayList<>(all);Logic.sort(s,"name");
    ok(s.get(0).label.equals("Alpha"),"sort name");
    s=new ArrayList<>(all);Logic.sort(s,"usage");ok(s.get(0).label.equals("Beta"),"sort usage");
    s=new ArrayList<>(all);Logic.sort(s,"activity");ok(s.get(0).blocked,"sort activity blocked first");
    ok(Logic.isNonEssential(a1,"com.defha.waffirha"),"media non-essential");
    ok(!Logic.isNonEssential(a2,"com.defha.waffirha"),"social essential-ish");
    ok(!Logic.isNonEssential(a3,"com.defha.waffirha"),"system not non-essential");
    // VPN decision
    List<String> v=Logic.vpnPackages(Arrays.asList("com.a","com.defha.waffirha","com.gone","com.a"),
      new HashSet<>(Arrays.asList("com.a","com.defha.waffirha")),"com.defha.waffirha");
    ok(v.size()==1&&v.get(0).equals("com.a"),"vpn packages dedup/own/uninstalled");
    ok(Logic.vpnPackages(null,null,"x").isEmpty(),"vpn null");
    // units
    ok(Logic.fmtBytes(512).equals("512 B"),"bytes");
    ok(Logic.fmtBytes(1536).contains("KiB"),"kib honest unit");
    ok(Logic.fmtBytes(-1).equals("—"),"unknown bytes");
    // chip names: known only, no invented marketing names
    ok(Logic.chipName("MT6789","mt6789").contains("Helio G99"),"g99");
    ok(Logic.chipName("XYZ123","xyz").equals("XYZ123"),"unknown chip raw");
    // evaluation: LT_9701-like inputs score sanely; stronger phone scores higher
    Logic.EvalIn in=new Logic.EvalIn();
    in.cores=8;in.maxGhz=2.2;in.ramGb=8;in.storageGb=256;in.storageFreePct=2;
    in.widthPx=1080;in.heightPx=2400;in.refreshHz=90;in.dpi=480;in.androidApi=31;
    in.batteryHealth=2;in.batteryTempC=34;in.batteryCapacityMah=5000;
    in.cameraMp=50;in.cameraCount=3;in.hasFlash=true;in.networkGen=2;in.signalDbm=-95;
    Logic.EvalOut o=Logic.evaluate(in);
    ok(o.overall>=55&&o.overall<=90,"overall sane: "+o.overall);
    ok(o.display>o.connectivity,"90Hz display beats 2G connectivity");
    Logic.EvalIn weak=new Logic.EvalIn();
    weak.cores=4;weak.maxGhz=1.4;weak.ramGb=2;weak.storageGb=32;weak.storageFreePct=10;
    weak.widthPx=720;weak.heightPx=1600;weak.refreshHz=60;weak.dpi=270;weak.androidApi=26;
    weak.batteryHealth=2;weak.batteryTempC=36;weak.cameraMp=8;weak.cameraCount=2;weak.networkGen=3;weak.signalDbm=-100;
    ok(Logic.evaluate(weak).overall<o.overall,"weak phone scores lower");
    Logic.EvalIn empty=new Logic.EvalIn();
    Logic.EvalOut eo=Logic.evaluate(empty);
    ok(eo.overall>=0&&eo.overall<=100,"empty inputs bounded");
    // category source honesty
    ok(Logic.isCategoryInferred("com.whatsapp",-1,false),"whatsapp cat inferred");
    ok(!Logic.isCategoryInferred("com.example.game",0,false),"official game cat not inferred");
    ok(Logic.isCategoryInferred("com.example.misc",-1,false),"other cat inferred");
    ok(!Logic.isCategoryInferred("com.android.settings",-1,true),"system flag cat real");
    ok(Logic.chipIsMapped("MT6789","mt6789"),"g99 mapped");
    ok(!Logic.chipIsMapped("XYZ123","xyz"),"unknown chip not mapped");
    // system catalog — honest names, groups, search, fav/recent
    java.util.List<Logic.Shortcut> scs=Logic.systemShortcuts();
    ok(scs.size()>=40,"catalog count "+scs.size());
    java.util.Set<String> ids=new java.util.HashSet<>();
    java.util.Set<String> primaries=new java.util.HashSet<>();
    java.util.Map<String,Integer> perGroup=new java.util.HashMap<>();
    boolean allEndGeneral=true,allNamed=true;
    for(Logic.Shortcut sc:scs){
      ids.add(sc.id);primaries.add(sc.actions[0]);
      perGroup.put(sc.group,perGroup.getOrDefault(sc.group,0)+1);
      if(!sc.actions[sc.actions.length-1].equals(Logic.ACTION_GENERAL_SETTINGS))allEndGeneral=false;
      if(sc.titleAr.isEmpty()||sc.titleEn.isEmpty()||sc.descAr.isEmpty()||sc.descEn.isEmpty()
         ||sc.group.isEmpty())allNamed=false;
      ok(!sc.descAr.contains("فتح فقط"),"no repeated opens-only phrase: "+sc.id);
    }
    ok(ids.size()==scs.size(),"shortcut ids unique");
    ok(allEndGeneral,"every chain ends at general Settings");
    ok(allNamed,"every shortcut grouped and named both languages");
    for(String g:new String[]{"permissions","usage","networks","system"})
      ok(perGroup.getOrDefault(g,0)>=7,"group populated: "+g+"="+perGroup.get(g));
    // misleading v1.3 cards are gone, merged into developer/location
    ok(!ids.contains("animation")&&!ids.contains("cellularAlways")&&!ids.contains("scanning"),
       "misleading cards removed");
    ok(Logic.shortcut("developer").descAr.contains("سرعة الحركات"),"developer desc mentions animation");
    ok(Logic.shortcut("location").descAr.contains("فحص Wi-Fi"),"location desc mentions scanning");
    String[] must={"permissionManager","usageAccess","overlay","writeSettings","unknownSources",
      "notificationAccess","dnd","accessibility","deviceAdmin","dataUsage","dataSaver",
      "batteryUsage","batterySaver","storage","apps","wifi","bluetooth","mobileNetwork",
      "hotspot","airplane","vpn","privateDns","nfc","location","about","systemUpdate",
      "developer","locale","inputMethod","dateTime","backupReset","accounts","security",
      "privacy","display","sound","notifications"};
    boolean allPresent=true;for(String m:must)if(!ids.contains(m))allPresent=false;
    ok(allPresent,"all required shortcuts present");
    ok(Logic.shortcut("wifi")!=null&&Logic.shortcut("nope")==null&&Logic.shortcut(null)==null,"shortcut lookup");
    String[] chain=Logic.shortcut("privateDns").actions;
    ok(Logic.firstResolvable(chain,new java.util.HashSet<>(Arrays.asList(chain[1],chain[2]))).equals(chain[1]),
       "first resolvable skips missing");
    ok(Logic.firstResolvable(null,null)==null,"null chain safe");
    ok(Logic.actionLabel(Logic.ACTION_GENERAL_SETTINGS,true).contains("العامة"),"fallback label ar");
    ok(Logic.actionLabel("android.settings.WIRELESS_SETTINGS",false).contains("Network"),"fallback label en");
    // search Arabic + English, group filter, favourites, recent order
    ok(Logic.filterShortcuts(scs,"بصمة","all",null,null).stream()
         .anyMatch(sc->sc.id.equals("security")),"search arabic fingerprint");
    ok(Logic.filterShortcuts(scs,"VPN","all",null,null).size()==1,"search vpn single");
    ok(Logic.filterShortcuts(scs,"بطاريه","all",null,null).size()>=2,"search arabic normalized teh");
    ok(Logic.filterShortcuts(scs,"","networks",null,null).stream()
         .allMatch(sc->sc.group.equals("networks")),"group filter networks");
    ok(Logic.filterShortcuts(scs,"zzzqqq","all",null,null).isEmpty(),"search no results");
    java.util.Set<String> favs=Logic.toggleFavourite(null,"wifi");
    ok(favs.contains("wifi")&&Logic.toggleFavourite(favs,"wifi").isEmpty(),"toggle favourite");
    ok(Logic.filterShortcuts(scs,"","fav",favs,null).size()==1,"fav filter");
    java.util.List<String> rec=Logic.pushRecent(Arrays.asList("wifi","vpn"),"vpn",6);
    ok(rec.get(0).equals("vpn")&&rec.size()==2,"recent dedup front");
    ok(Logic.pushRecent(rec,"apps",2).size()==2,"recent capped");
    java.util.List<Logic.Shortcut> recShown=Logic.filterShortcuts(scs,"","recent",null,rec);
    ok(recShown.get(0).id.equals("vpn"),"recent order preserved");
    ok(Logic.parseIdList("wifi,,vpn,wifi").size()==2,"parse id list dedup");
    ok(Logic.joinIdList(rec).equals("vpn,wifi"),"join id list");
    // scroll preservation clamps
    ok(Logic.clampScroll(500,Integer.MAX_VALUE)==500,"scroll kept");
    ok(Logic.clampScroll(-10,100)==0,"scroll negative clamped");
    ok(Logic.clampScroll(500,300)==300,"scroll max clamped");
    ok(Logic.clampIndex(9,5)==4,"list index clamped");
    ok(Logic.clampIndex(-1,5)==0,"list index negative");
    ok(Logic.clampIndex(3,0)==0,"list index empty");
    // card isolation — a failing builder becomes the fallback, never a crash
    ok(Logic.isolate(()->"card",e->"error").equals("card"),"isolate passes value");
    ok(Logic.isolate(()->{throw new RuntimeException("boom");},e->"error:"+e.getMessage())
       .equals("error:boom"),"isolate catches exception");
    ok(Logic.isolate(()->{throw new AssertionError("fatal-ish");},e->"error")
       .equals("error"),"isolate catches Error too");
    // section naming for crash reports
    ok(Logic.sectionName(2,0,null).equals("system"),"section system");
    ok(Logic.sectionName(2,0,"wifi").contains("action=wifi"),"section action");
    ok(Logic.sectionName(3,2,null).equals("device/evaluation"),"section evaluation");
    ok(Logic.sectionName(0,0,null).equals("home"),"section home");
    // crash report formatting
    String rep=Logic.crashReport("2026-12-29 08:08:54","system","java.lang.RuntimeException: x\n\tat A.b(A.java:1)");
    ok(rep.contains("Time: 2026-12-29 08:08:54"),"crash report time");
    ok(rep.contains("Section: system"),"crash report section");
    ok(rep.contains("RuntimeException: x"),"crash report stack");
    ok(Logic.crashReport(null,null,null).contains("unknown section"),"crash report nulls");
    StringBuilder big=new StringBuilder();for(int i=0;i<9000;i++)big.append('x');
    ok(Logic.crashReport("t","system",big.toString()).length()<6500,"crash report capped");
    ok(Logic.stackTraceString(new IllegalStateException("z")).contains("IllegalStateException: z"),
       "stack trace string");
    ok(Logic.stackTraceString(null).contains("no throwable"),"stack trace null");
    // storage screen math
    ok(Logic.storagePct(50,200)==25,"storage pct quarter");
    ok(Logic.storagePct(300,200)==100,"storage pct clamped");
    ok(Logic.storagePct(10,0)==0,"storage pct unknown total");
    ok(Logic.storagePct(-5,100)==0,"storage pct negative");
    ok(Logic.storageOther(1000,400,100,200,50)==250,"storage other remainder");
    ok(Logic.storageOther(100,400,-1,-1,-1)==0,"storage other never negative");
    ok(Logic.storageOther(500,-1,-1,-1,-1)==500,"storage other unknowns zero");
    ok(Logic.shortcut("storage").descAr.contains("داخل التطبيق"),"storage opens in-app screen");
    ok(!Logic.shortcut("backupReset").descAr.contains("تمسح كل شيء"),"backup desc calm");

    // per-app rules — modes, priority, schedule, limits, backup
    RuleLogic.Ctx ctx=new RuleLogic.Ctx();
    ctx.dayOfWeek=2;ctx.minuteOfDay=12*60;ctx.nowMs=1000000;ctx.network="wifi";
    RuleLogic.AppRule r=new RuleLogic.AppRule("com.x");
    ok(!RuleLogic.decide(r,ctx).blocked,"default allowed");
    r.mode="block";ok(RuleLogic.decide(r,ctx).blocked,"always blocked");
    r.mode="allow";r.net="mobile";
    ok(RuleLogic.decide(r,ctx).blocked,"wifi-only mismatch blocks on wifi for mobile rule");
    ctx.network="mobile";ok(!RuleLogic.decide(r,ctx).blocked,"mobile rule allowed on mobile");
    r.net="both";ctx.network="wifi";
    // allow-when-open
    r.mode="open";ctx.foreground="com.other";
    ok(RuleLogic.decide(r,ctx).blocked,"open-mode blocked when not foreground");
    ctx.foreground="com.x";ok(!RuleLogic.decide(r,ctx).blocked,"open-mode allowed in foreground");
    ctx.foreground="com.other";r.graceMin=5;
    ctx.leftAt.put("com.x",ctx.nowMs-3*60000L);
    ok(!RuleLogic.decide(r,ctx).blocked,"grace keeps allowed");
    ctx.leftAt.put("com.x",ctx.nowMs-6*60000L);
    ok(RuleLogic.decide(r,ctx).blocked,"grace expired blocks");
    ctx.usageAccess=false;ctx.foreground="com.x";
    ok(RuleLogic.decide(r,ctx).blocked,"no usage access stays blocked");
    ok(RuleLogic.decide(r,ctx).reason.equals("needs-usage-access"),"needs access reason");
    ctx.usageAccess=true;r.graceMin=0;
    // schedule window incl. overnight + day mask
    ok(RuleLogic.inWindow(127,2,22*60,7*60,23*60),"overnight late in window");
    ok(RuleLogic.inWindow(127,3,22*60,7*60,6*60),"overnight early in window");
    ok(!RuleLogic.inWindow(127,2,22*60,7*60,12*60),"midday outside overnight");
    ok(RuleLogic.inWindow(1<<1,2,9*60,17*60,12*60),"monday bit window");
    ok(!RuleLogic.inWindow(1<<1,3,9*60,17*60,12*60),"tuesday not in monday mask");
    ok(!RuleLogic.inWindow(127,2,600,600,600),"empty window never");
    // schedule mode + profile priority over schedule, explicit allow over profile
    r.mode="schedule";r.schedEnabled=true;r.startMin=9*60;r.endMin=17*60;r.daysMask=127;
    ctx.minuteOfDay=12*60;ctx.foreground=null;
    ok(RuleLogic.decide(r,ctx).blocked,"inside own schedule blocked");
    ctx.minuteOfDay=20*60;ok(!RuleLogic.decide(r,ctx).blocked,"outside own schedule allowed");
    r.setProfile("sleep",true);ctx.activeProfiles.add("sleep");
    ok(RuleLogic.decide(r,ctx).blocked,"active profile blocks schedule app");
    ok(RuleLogic.decide(r,ctx).reason.equals("profile:sleep"),"profile reason");
    r.mode="allow";ok(!RuleLogic.decide(r,ctx).blocked,"explicit allow beats profile");
    r.mode="open";ctx.foreground="com.x";
    ok(!RuleLogic.decide(r,ctx).blocked,"explicit open beats profile while open");
    // global schedule
    r.mode="schedule";r.profiles="";ctx.activeProfiles.clear();
    ctx.globalSchedEnabled=true;ctx.globalStart=19*60;ctx.globalEnd=23*60;ctx.minuteOfDay=20*60;
    ok(RuleLogic.decide(r,ctx).blocked,"global schedule blocks");
    ctx.globalSchedEnabled=false;
    // daily limit: notify does not block, block does and outranks allow
    r.mode="allow";r.limitMb=100;r.limitAction="notify";
    ctx.usageTodayBytes=150L*1048576L;
    ok(!RuleLogic.decide(r,ctx).blocked,"limit notify only");
    ok(RuleLogic.limitReached(r,ctx.usageTodayBytes),"limit reached");
    r.limitAction="block";
    ok(RuleLogic.decide(r,ctx).blocked,"limit block rest of day");
    ctx.usageTodayBytes=50L*1048576L;
    ok(!RuleLogic.decide(r,ctx).blocked,"under limit allowed");
    ctx.usageTodayBytes=-1;
    ok(!RuleLogic.decide(r,ctx).blocked,"unknown usage never blocks by limit");
    // encode/decode round trip + migration
    r.mode="open";r.graceMin=5;r.net="wifi";r.schedEnabled=true;r.daysMask=65;
    r.startMin=600;r.endMin=900;r.limitMb=250;r.limitAction="block";
    r.notifyChange=true;r.setProfile("study",true);r.setProfile("work",true);
    RuleLogic.AppRule r2=RuleLogic.AppRule.decode(r.encode());
    ok(r2.mode.equals("open")&&r2.graceMin==5&&r2.net.equals("wifi")&&r2.daysMask==65
      &&r2.limitMb==250&&r2.notifyChange&&r2.inProfile("study")&&r2.inProfile("work"),
      "rule encode/decode round trip");
    ok(new RuleLogic.AppRule("com.y").isDefault(),"fresh rule default");
    ok(RuleLogic.AppRule.decode("garbage")==null||RuleLogic.AppRule.decode("garbage").mode.equals("allow"),"garbage rule safe");
    Map<String,RuleLogic.AppRule> mig=RuleLogic.migrateBlocked(
      new HashSet<>(Arrays.asList("com.a","com.b","")));
    ok(mig.size()==2&&mig.get("com.a").mode.equals("block"),"legacy migration to block rules");
    // next boundary
    ok(RuleLogic.minutesUntilNext(12*60,Arrays.asList(13*60,9*60))==60,"next boundary hour");
    ok(RuleLogic.minutesUntilNext(23*60,Arrays.asList(0))==60,"next boundary midnight");
    ok(RuleLogic.fmtMinute(7*60+5).equals("07:05"),"fmt minute");
    // permission groups
    ok("camera".equals(RuleLogic.permissionGroup("android.permission.CAMERA")),"perm camera");
    ok("mic".equals(RuleLogic.permissionGroup("android.permission.RECORD_AUDIO")),"perm mic");
    ok("location".equals(RuleLogic.permissionGroup("android.permission.ACCESS_FINE_LOCATION")),"perm location");
    ok("photos".equals(RuleLogic.permissionGroup("android.permission.READ_MEDIA_IMAGES")),"perm photos");
    ok(RuleLogic.permissionGroup("android.permission.INTERNET")==null,"perm internet ungrouped");
    // theme/font
    ok(RuleLogic.resolveDark("light",true)==false,"theme light wins");
    ok(RuleLogic.resolveDark("dark",false)==true,"theme dark wins");
    ok(RuleLogic.resolveDark("system",true)==true,"theme system dark");
    ok(RuleLogic.fontScale("large")>1f&&RuleLogic.fontScale("small")<1f,"font scales");
    // backup round trip incl. Arabic + quotes in settings
    RuleLogic.Backup bk=new RuleLogic.Backup();
    bk.rules.put(r.pkg,r);
    RuleLogic.Profile pr=new RuleLogic.Profile("sleep");
    pr.autoEnabled=true;pr.daysMask=127;pr.startMin=1380;pr.endMin=420;
    bk.profiles.put("sleep",pr);
    bk.favs.add("wifi");bk.recent.add("storage");
    bk.settings.put("theme","light");bk.settings.put("note","عربي \"quoted\" \\ test");
    String json=RuleLogic.buildBackup(bk);
    RuleLogic.Backup bk2=RuleLogic.parseBackup(json);
    ok(bk2.rules.size()==1&&bk2.rules.get("com.x").mode.equals("open"),"backup rules round trip");
    ok(bk2.profiles.get("sleep").autoEnabled&&bk2.profiles.get("sleep").startMin==1380,"backup profile round trip");
    ok(bk2.favs.contains("wifi")&&bk2.recent.contains("storage"),"backup favs/recent");
    ok("light".equals(bk2.settings.get("theme")),"backup settings");
    ok(bk2.settings.get("note").contains("عربي"),"backup arabic survives");
    boolean threw=false;
    try{RuleLogic.parseBackup("{not json");}catch(Exception e){threw=true;}
    ok(threw,"bad backup rejected");

    // honest numbers — split usage, nominal capacity, units
    Logic.UsageSplit sp=new Logic.UsageSplit();
    sp.add(1,2L*1073741824L,512L*1048576L);   // Wi-Fi down 2GiB up 0.5GiB
    sp.add(0,400L*1048576L,100L*1048576L);    // mobile 500MiB
    ok(sp.wifi()==2684354560L,"wifi split total");
    ok(sp.mobile()==524288000L,"mobile split total");
    ok(sp.total()==sp.wifi()+sp.mobile(),"split sums to total");
    ok(sp.hasWifi()&&sp.hasMobile(),"split presence");
    Logic.UsageSplit emptySplit=new Logic.UsageSplit();
    ok(!emptySplit.hasWifi()&&emptySplit.total()==0,"empty split unknown wifi");
    emptySplit.add(0,10,5);
    ok(!emptySplit.hasWifi()&&emptySplit.mobile()==15,"mobile only split");
    // LT_9701-like: 256GB sold, data partition ~230GiB; 8GB RAM, totalMem ~7.6GiB
    ok(Logic.nominalStorageGb((long)(230.0*1073741824L))==256,"256 nominal from 230GiB");
    ok(Logic.nominalStorageGb((long)(110.0*1073741824L))==128,"128 nominal");
    ok(Logic.nominalStorageGb((long)(58.0*1073741824L))==64,"64 nominal");
    ok(Logic.nominalStorageGb(0)==0,"nominal unknown storage");
    ok(Logic.nominalRamGb((long)(7.6*1073741824L))==8,"8 nominal ram");
    ok(Logic.nominalRamGb((long)(11.4*1073741824L))==12,"12 nominal ram");
    ok(Logic.nominalRamGb((long)(5.7*1073741824L))==6,"6 nominal ram");
    ok(Logic.nominalRamGb(0)==0,"nominal unknown ram");
    ok(Logic.fmtBytes(3L*1073741824L).equals("3.0 GiB"),"gib label");
    ok(Logic.fmtGb(8L*1073741824L).equals("8.0 GiB"),"fmtGb gib");
    ok(Logic.fractionOf(50,200)==0.25f,"ring fraction");
    ok(Logic.fractionOf(300,200)==1f,"ring fraction clamped");
    ok(Logic.fractionOf(10,0)==0f,"ring fraction unknown");
    ok(Logic.tempFraction(25)==0.5f&&Logic.tempFraction(60)==1f&&Logic.tempFraction(0)==0f,
       "temp fraction");
    // background choice + backup carries name only
    ok(Logic.validBgChoice("ocean").equals("ocean"),"bg ocean valid");
    ok(Logic.validBgChoice("nope").equals("default"),"bg invalid default");
    ok(Logic.validBgChoice(null).equals("default"),"bg null default");
    ok(Logic.bgIsLight("sand")&&Logic.bgIsLight("sky")&&!Logic.bgIsLight("midnight"),
       "bg light set");
    ok(Logic.clampPercent(140)==100&&Logic.clampPercent(-3)==0,"bg percent clamp");
    ok(Logic.bgBackupValue("photo").equals("photo"),"bg backup name only");
    RuleLogic.Backup bkBg=new RuleLogic.Backup();
    bkBg.settings.put("bg_choice",Logic.bgBackupValue("photo"));
    bkBg.settings.put("bg_dim","45");
    RuleLogic.Backup bkBg2=RuleLogic.parseBackup(RuleLogic.buildBackup(bkBg));
    ok("photo".equals(bkBg2.settings.get("bg_choice")),"bg backup round trip");
    // every shortcut has a drawn-icon kind, none falls back blindly
    java.util.Set<String> kinds=new java.util.HashSet<>();
    for(Logic.Shortcut sc:Logic.systemShortcuts()){
      String k=Logic.iconKindForShortcut(sc.id);
      ok(k!=null&&!k.isEmpty(),"icon kind for "+sc.id);
      kinds.add(k);
    }
    ok(kinds.size()>=20,"icon kinds varied: "+kinds.size());
    ok(Logic.iconKindForShortcut("wifi").equals("wifi"),"wifi icon kind");
    ok(Logic.iconKindForShortcut("storage").equals("storage"),"storage icon kind");
    ok(Logic.iconKindForShortcut(null).equals("info"),"icon kind null safe");
    // backup integrity checksum + identity
    RuleLogic.Backup bkC=new RuleLogic.Backup();
    bkC.settings.put("theme","dark");
    String jsonC=RuleLogic.buildBackup(bkC);
    ok(jsonC.contains("\"checksum\""),"backup has checksum");
    ok("dark".equals(RuleLogic.parseBackup(jsonC).settings.get("theme")),
       "backup checksum round trip");
    boolean tamperThrew=false;
    try{RuleLogic.parseBackup(jsonC.replace("dark","light"));}
    catch(Exception e){tamperThrew=true;}
    ok(tamperThrew,"tampered backup rejected");
    boolean identityThrew=false;
    try{RuleLogic.parseBackup("{}");}
    catch(Exception e){identityThrew=true;}
    ok(identityThrew,"empty object not a backup");
    boolean deepThrew=false;
    StringBuilder deep=new StringBuilder();
    for(int i=0;i<60;i++)deep.append("{\"a\":");
    deep.append("1");
    for(int i=0;i<60;i++)deep.append("}");
    try{RuleLogic.parseBackup(deep.toString());}
    catch(Exception e){deepThrew=true;}
    ok(deepThrew,"deep json rejected");
    // pre-v1.8 backup without checksum still imports
    String legacy="{\"app\":\"My Phone\",\"version\":16,\"rules\":[],"
      +"\"profiles\":[],\"favs\":[],\"recent\":[],\"settings\":{\"lang\":\"ar\"}}";
    ok("ar".equals(RuleLogic.parseBackup(legacy).settings.get("lang")),
       "legacy backup imports");

    // info-row stacking (baseband squeeze regression)
    ok(Logic.longInfoValue("النطاق الأساسي",
      "MOLY.LR13.R2.MP.V149.P2,MOLY.LR13.R2.MP.V149.P2"),"long baseband stacks");
    ok(!Logic.longInfoValue("الطراز","LT_9701"),"short model stays inline");
    ok(!Logic.longInfoValue("نظام التشغيل","Android 12 (API 31)"),"os stays inline");
    ok(Logic.longInfoValue("رقم البناء","LT M9701_V33_23-10-2025-extra-long-build"),
       "long build stacks");
    ok(Logic.longInfoValue("Baseband","MOLY.LR13.R2.MP.V149.P2"),"long token stacks");
    ok(!Logic.longInfoValue("RAM","7.6 GiB \u22488GB"),"ram stays inline");
    ok(!Logic.longInfoValue(null,null),"nulls safe");

    // i18n completeness: no Arabic leaking into English mode and no
    // untranslated English leaking into Arabic mode, outside an explicit
    // allowlist (proper nouns / agreed terms). Scans every T("ar","en")
    // pair and ar?"ar":"en" pair in the app sources.
    {
      Set<String> allowLatin=new HashSet<>(Arrays.asList(
        "My","Phone","Wi","Fi","VPN","GiB","MiB","GB","MB","KB","TB","B",
        "Android","API","SIM","NFC","APN","DNS","Bluetooth","YouTube",
        "Telegram","Instagram","WhatsApp","GitHub","Dev","Mishari",
        "English","RAM","Hz","GHz","mAh","USB","SMS","Material","Symbols",
        "Google","Apache","MP","dpi","dBm","V","C","G","LT","MOLY"));
      // The language switcher names both languages on purpose.
      Set<String> allowArabicInEnglish=new HashSet<>(Arrays.asList(
        "App language: English \u2014 \u0627\u0644\u0639\u0631\u0628\u064a\u0629"));
      Pattern arabic=Pattern.compile("[\u0600-\u06FF]");
      Pattern latinWord=Pattern.compile("[A-Za-z]{2,}");
      Pattern pair=Pattern.compile(
        "(?:\\bT\\(|\\bar\\?)\\s*\"((?:[^\"\\\\]|\\\\.)*)\"\\s*[,\\:]\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
      int audited=0;List<String> leaks=new ArrayList<>();
      Path dir=Paths.get("app/src/main/java/com/defha/waffirha");
      try(java.util.stream.Stream<Path> walk=Files.walk(dir)){
        for(Path f:(Iterable<Path>)walk.filter(x->x.toString().endsWith(".java"))::iterator){
          String src=new String(Files.readAllBytes(f),"UTF-8");
          Matcher m=pair.matcher(src);
          while(m.find()){
            String arS=m.group(1),enS=m.group(2);
            if(!arabic.matcher(arS).find())continue; // e.g. ar?"en":"ar"
            audited++;
            if(arabic.matcher(enS).find()&&!allowArabicInEnglish.contains(enS))
              leaks.add(f.getFileName()+" AR-in-EN: "+enS);
            Matcher w=latinWord.matcher(arS);
            while(w.find())if(!allowLatin.contains(w.group())){
              leaks.add(f.getFileName()+" EN-in-AR: "+w.group()+" in "+arS);break;}
          }
        }
      }catch(IOException e){throw new AssertionError("i18n scan: "+e);}
      System.out.println("i18n pairs audited: "+audited);
      ok(audited>=550,"i18n catalog audited, got "+audited);
      ok(leaks.isEmpty(),"i18n leaks: "+leaks);
    }
    System.out.println("ALL TESTS PASSED: "+n);
  }
}
