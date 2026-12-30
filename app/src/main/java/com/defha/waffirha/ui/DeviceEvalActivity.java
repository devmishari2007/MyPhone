package com.defha.waffirha.ui;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Camera;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.net.Network;
import android.os.BatteryManager;
import android.os.Build;
import android.os.StatFs;
import android.telephony.SignalStrength;
import android.telephony.TelephonyManager;
import android.util.DisplayMetrics;
import android.util.Size;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import com.defha.waffirha.R;
import com.defha.waffirha.core.Logic;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;







/** Device information sections and the phone evaluation. */
public abstract class DeviceEvalActivity extends SystemStorageActivity {
  String sysProp(String k){
    try{Class<?> c=Class.forName("android.os.SystemProperties");
      Object v=c.getMethod("get",String.class,String.class).invoke(null,k,"");
      return v==null?"":String.valueOf(v);}catch(Exception e){return "";}
  }
  boolean isRooted(){
    String[] paths={"/system/bin/su","/system/xbin/su","/sbin/su","/data/adb/magisk","/system/app/Superuser.apk"};
    for(String p:paths)if(new File(p).exists())return true;
    try{getPackageManager().getPackageInfo("com.topjohnwu.magisk",0);return true;}catch(Exception e){return false;}
  }
  double maxGhz(){
    double best=0;
    for(int i=0;i<16;i++){
      try{BufferedReader r=new BufferedReader(new FileReader("/sys/devices/system/cpu/cpu"+i+"/cpufreq/cpuinfo_max_freq"));
        String s=r.readLine();r.close();if(s!=null)best=Math.max(best,Long.parseLong(s.trim())/1e6);}catch(Exception ignored){}
    }
    return best;
  }
  double cameraMp(){
    try{
      CameraManager cm=(CameraManager)getSystemService(CAMERA_SERVICE);double best=0;
      for(String id:cm.getCameraIdList()){
        CameraCharacteristics ch=cm.getCameraCharacteristics(id);
        Size s=ch.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE);
        if(s!=null)best=Math.max(best,s.getWidth()*(double)s.getHeight()/1e6);
      }
      return best;
    }catch(Exception e){return 0;}
  }
  int cameraCount(){try{return ((CameraManager)getSystemService(CAMERA_SERVICE)).getCameraIdList().length;}catch(Exception e){return 0;}}
  boolean hasFlash(){
    try{CameraManager cm=(CameraManager)getSystemService(CAMERA_SERVICE);
      for(String id:cm.getCameraIdList()){
        Boolean f=cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
        if(f!=null&&f)return true;}
    }catch(Exception ignored){}return false;
  }
  LinearLayout infoCard(String title,String[][] rows){return infoCard(title,"device",CY,rows);}
  LinearLayout infoCard(String title,String glyph,int color,String[][] rows){
    LinearLayout c=card();
    LinearLayout hr=row();hr.addView(iconChipKind(glyph,color,38));
    TextView ht=tv("  "+title,16,TX,true);hr.addView(ht);
    hr.setPadding(0,0,0,dp(6));c.addView(hr);
    for(String[] r:rows)c.addView(infoRow(r[0],r[1]));
    return c;
  }

  // one information row that can never squeeze its label into
  // vertical letters (the long baseband value did exactly that). Short
  // values sit beside a label with a protected minimum width; long
  // values stack full-width under their label and copy on tap.
  View infoRow(String label,String value){
    String val=value==null?"":value;
    if(Logic.longInfoValue(label,val)){
      LinearLayout colL=col();colL.setPadding(0,dp(6),0,dp(6));
      TextView lab=tv(label,13,MUT,false);lab.setMinWidth(dp(96));
      colL.addView(lab,new LinearLayout.LayoutParams(-1,-2));
      TextView v=tv(val,13.5f,TX,true);
      v.setTextDirection(View.TEXT_DIRECTION_LOCALE);
      v.setPadding(0,dp(3),0,0);v.setLineSpacing(0,1.15f);
      colL.addView(v,new LinearLayout.LayoutParams(-1,-2));
      colL.setClickable(true);
      colL.setOnClickListener(x->{
        ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText(label,val));
        showBanner(T("نُسخت القيمة: "+label,"Copied: "+label),0,null);});
      return colL;
    }
    LinearLayout rowL=row();rowL.setPadding(0,dp(5),0,dp(5));
    TextView lab=tv(label,13,MUT,false);lab.setMinWidth(dp(96));
    lab.setPadding(0,0,dp(10),0);
    rowL.addView(lab,new LinearLayout.LayoutParams(0,-2,1f));
    TextView v=tv(val,13,TX,true);v.setGravity(Gravity.END);
    v.setLineSpacing(0,1.15f);
    rowL.addView(v,new LinearLayout.LayoutParams(0,-2,1.35f));
    rowL.setClickable(true);
    rowL.setOnClickListener(x->{
      ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
      cm.setPrimaryClip(ClipData.newPlainText(label,val));
      showBanner(T("نُسخت القيمة: "+label,"Copied: "+label),0,null);});
    return rowL;
  }
  String na(){return T("غير متاح","Unavailable");}
  String orNa(String s){return s==null||s.isEmpty()||s.equalsIgnoreCase("unknown")?na():s;}

  View deviceView(){
    LinearLayout outer=col();
    // Sticky summary header + segmented switch; only the content scrolls.
    LinearLayout head=card();head.setBackground(grad(HERO1,HERO2,HERO_LINE,24));
    LinearLayout hr=row();hr.addView(iconChipKind("device",CY,48));
    LinearLayout hm=col();hm.setPadding(dp(12),0,0,0);
    hm.addView(tv(deviceName(),20,TX,true));
    hm.addView(tv("Android "+Build.VERSION.RELEASE+" · "+chipLabel(),13,MUT,false));
    hr.addView(hm,new LinearLayout.LayoutParams(0,-2,1));
    head.addView(hr);
    LinearLayout mini=row();mini.setPadding(0,dp(10),0,0);
    String[] minis={"RAM "+Logic.fmtGb(totalRam())
        +(Logic.nominalRamGb(totalRam())>0?" ≈"+Logic.nominalRamGb(totalRam())+"GB":""),
      Logic.fmtGb(statFs().getTotalBytes())
        +(Logic.nominalStorageGb(statFs().getTotalBytes())>0
          ?" ≈"+Logic.nominalStorageGb(statFs().getTotalBytes())+"GB":""),
      Math.round(refreshHz())+"Hz",batteryPct()+"%"};
    for(String mv:minis){
      TextView chip=tv(mv,12,CY,true);chip.setGravity(Gravity.CENTER);
      chip.setBackground(round(CHIP_BG,LINE,14));chip.setPadding(dp(8),dp(6),dp(8),dp(6));
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
      lp.setMargins(dp(3),0,dp(3),0);chip.setLayoutParams(lp);mini.addView(chip);
    }
    head.addView(mini);
    outer.addView(head);
    LinearLayout segWrap=card();segWrap.setPadding(dp(6),dp(6),dp(6),dp(6));
    LinearLayout seg=row();
    String[] segNames={T("السوفت وير","Software"),T("الهارد وير","Hardware"),T("تقييم الهاتف","Evaluation")};
    for(int i=0;i<3;i++){final int idx=i;
      Button b=btn(segNames[i],i==deviceSection?CY:CARD,i==deviceSection?0xFF06281A:MUT);
      b.setTextSize(13);
      b.setOnClickListener(v->{if(idx!=deviceSection)goDevice(idx);});
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(52),1);
      lp.setMargins(dp(3),0,dp(3),0);b.setLayoutParams(lp);seg.addView(b);
    }
    segWrap.addView(seg);
    outer.addView(segWrap);
    LinearLayout page=col();page.setPadding(0,dp(2),0,dp(16));
    page.addView(sourceRow(()->showTabFresh(3)));
    if(deviceSection==0)softwareSection(page);
    else if(deviceSection==1)hardwareSection(page);
    else evalSection(page);
    ScrollView sv=scroll(page);tabScrolls[3]=sv;
    outer.addView(sv,new LinearLayout.LayoutParams(-1,0,1));
    return outer;
  }
  void softwareSection(LinearLayout page){
    TelephonyManager tm=(TelephonyManager)getSystemService(TELEPHONY_SERVICE);
    String simOp=tm==null?"":tm.getSimOperator(), netOp=tm==null?"":tm.getNetworkOperator();
    String fmtOp=simOp!=null&&simOp.length()>=5?simOp.substring(0,3)+"-"+simOp.substring(3):orNa(simOp);
    String fmtNet=netOp!=null&&netOp.length()>=5?netOp.substring(0,3)+"-"+netOp.substring(3):orNa(netOp);
    String vb=sysProp("ro.boot.verifiedbootstate"), locked=sysProp("ro.boot.flash.locked");
    String boot=vb.isEmpty()&&locked.isEmpty()?T("غير قابل للتحقق من تطبيق عادي","Cannot verify from a normal app")
      :(vb+" "+(locked.equals("1")?T("· مقفل","· locked"):locked.equals("0")?T("· مفتوح","· unlocked"):"")).trim();
    boolean match=simOp!=null&&!simOp.isEmpty()&&simOp.equals(netOp);
    page.addView(infoCard(T("حالة الجهاز والشبكة","Device & network status"),"signal",GN,new String[][]{
      {T("حالة البوتلودر","Bootloader"),boot},
      {T("الروت","Root"),isRooted()?T("موجود (فحص ملفات/حزم، بلا تنفيذ)","Present (file/package check, not executed)"):T("غير ظاهر","Not detected")},
      {T("رمز الشريحة","SIM code"),fmtOp+" "+orNa(tm==null?"":tm.getSimOperatorName())},
      {T("رمز الشبكة","Network code"),fmtNet+" "+orNa(tm==null?"":tm.getNetworkOperatorName())},
      {T("تطابق الشريحة والشبكة","SIM/network match"),match?T("متطابقان — وهذا وحده لا يثبت فتح الشبكة","Match — this alone does not prove network unlock"):T("غير متطابقين أو غير متاح","No match or unavailable")},
      {T("حالة الشريحة","SIM state"),simStateName(tm==null?-1:tm.getSimState())},
    }));
    page.addView(infoCard(T("الهوية والنظام","Identity & system"),"info",CY,new String[][]{
      {T("الشركة المصنعة","Manufacturer"),orNa(Build.MANUFACTURER)},
      {T("الطراز","Model"),orNa(Build.MODEL)},
      {T("الاسم الرمزي","Codename"),orNa(Build.DEVICE)},
      {T("نظام التشغيل","OS"),"Android "+Build.VERSION.RELEASE+" (API "+Build.VERSION.SDK_INT+")"},
      {T("التحديث الأمني","Security patch"),orNa(Build.VERSION.SECURITY_PATCH)},
      {T("رقم البناء","Build"),orNa(Build.DISPLAY)},
      {T("النطاق الأساسي","Baseband"),orNa(Build.getRadioVersion())},
    }));
  }
  String simStateName(int s){
    switch(s){
      case TelephonyManager.SIM_STATE_READY:return T("جاهزة","Ready");
      case TelephonyManager.SIM_STATE_ABSENT:return T("غير موجودة","Absent");
      case TelephonyManager.SIM_STATE_PIN_REQUIRED:return "PIN";
      case TelephonyManager.SIM_STATE_PUK_REQUIRED:return "PUK";
      case TelephonyManager.SIM_STATE_NETWORK_LOCKED:return T("مقفلة على شبكة","Network locked");
      default:return na();
    }
  }
  void hardwareSection(LinearLayout page){
    DisplayMetrics m=metrics();StatFs sf=statFs();Intent bat=batteryIntent();
    double ghz=maxGhz();
    String socRaw=Build.VERSION.SDK_INT>=31?Build.SOC_MODEL:"";
    String chipRaw=(socRaw!=null&&!socRaw.isEmpty()&&!socRaw.equalsIgnoreCase("unknown"))?socRaw:orNa(Build.HARDWARE);
    page.addView(infoCard(T("المعالج والعتاد","Processor & hardware"),"apps",PU,new String[][]{
      {T("رمز الشريحة الخام (من الجهاز)","Raw chip code (from device)"),chipRaw},
      {T("اسم الشريحة","Chip name"),chipLabel()+(Logic.chipIsMapped(socRaw,Build.HARDWARE)
        ?T(" — الاسم التسويقي من جدول مقابلة"," — marketing name from lookup table"):"")},
      {T("اللوحة","Board"),orNa(Build.BOARD)},
      {T("أنوية المعالج","CPU cores"),Runtime.getRuntime().availableProcessors()+(ghz>0?" · "+String.format(Locale.US,"%.2f GHz",ghz):"")},
      {T("المعمارية","Architecture"),Build.SUPPORTED_ABIS.length>0?Build.SUPPORTED_ABIS[0]:na()},
    }));
    page.addView(infoCard(T("الذاكرة والتخزين","Memory & storage"),"storage",CY,new String[][]{
      {T("الذاكرة العشوائية RAM","RAM"),ramLine(totalRam(),availRam())},
      {T("التخزين الداخلي","Internal storage"),storageLine(sf.getTotalBytes(),sf.getAvailableBytes())},
      {T("المستعمل من التخزين","Storage used"),Logic.fmtBytes(Math.max(0,sf.getTotalBytes()-sf.getAvailableBytes()))
        +" ("+Logic.storagePct(Math.max(0,sf.getTotalBytes()-sf.getAvailableBytes()),sf.getTotalBytes())+"%)"},
      {T("ملاحظة","Note"),T("الفرق بين المقاس والاسمي محجوز للنظام ونواته وعتاده","Measured-vs-nominal gap is reserved for system, kernel and hardware")},
    }));
    double diagIn=Math.sqrt(Math.pow(m.widthPixels/(double)m.xdpi,2)
      +Math.pow(m.heightPixels/(double)m.ydpi,2));
    page.addView(infoCard(T("الشاشة والعرض","Display"),"display",AM,new String[][]{
      {T("دقة الشاشة (مقاسة)","Resolution (measured)"),m.widthPixels+" × "+m.heightPixels+" px"},
      {T("حجم الشاشة","Screen size"),diagIn>0&&diagIn<20
        ?"≈ "+String.format(Locale.US,"%.1f",diagIn)+T(" بوصة (تقريبي من كثافة النظام)"," in (approx. from system density)"):na()},
      {T("كثافة البكسل","Density"),m.densityDpi+" dpi"},
      {T("معدل التحديث (من النظام)","Refresh rate (from system)"),Math.round(refreshHz())+" Hz"},
    }));
    String temp=na(),volt=na(),tech=na(),health=na();
    if(bat!=null){
      int t=bat.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,-1);
      if(t>=0)temp=String.format(Locale.US,"%.1f °C",t/10.0);
      int v=bat.getIntExtra(BatteryManager.EXTRA_VOLTAGE,-1);
      if(v>0)volt=String.format(Locale.US,"%.2f V",v/1000.0);
      tech=orNa(bat.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY));
      int h=bat.getIntExtra(BatteryManager.EXTRA_HEALTH,1);
      health=h==BatteryManager.BATTERY_HEALTH_GOOD?T("جيدة","Good"):h==BatteryManager.BATTERY_HEALTH_OVERHEAT?T("ساخنة","Overheat"):na();
    }
    String capEst=na();
    try{BatteryManager bm=(BatteryManager)getSystemService(BATTERY_SERVICE);
      int charge=bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
      int pct=batteryPct();
      if(charge>0&&pct>0)capEst="≈ "+Math.round(charge/1000.0/(pct/100.0))+" mAh "
        +T("(تقدير محسوب من عداد الشحن)","(estimate computed from charge counter)");
    }catch(Exception ignored){}
    page.addView(infoCard(T("البطارية","Battery"),"battery",GN,new String[][]{
      {T("نسبة الشحن (من النظام)","Charge (from system)"),batteryPct()+"%"},
      {T("السعة التقديرية","Estimated capacity"),capEst},
      {T("درجة حرارة البطارية (من النظام)","Battery temperature (from system)"),temp},
      {T("الجهد الكهربائي","Voltage"),volt},
      {T("تقنية البطارية","Technology"),tech},
      {T("الصحة","Health"),health},
    }));
    double cmp=cameraMp();
    page.addView(infoCard(T("الكاميرا","Camera"),"camera",PU,new String[][]{
      {T("عدد الكاميرات (من النظام)","Camera count (from system)"),String.valueOf(cameraCount())},
      {T("أعلى دقة حساس","Top sensor resolution"),cmp>0?"≈ "+Math.round(cmp)+" MP "
        +T("(تقريبي من مصفوفة الحساس، لا جودة الصورة)","(approx. from sensor array, not image quality)"):na()},
      {T("فلاش","Flash"),hasFlash()?T("موجود","Present"):T("غير ظاهر","Not detected")},
    }));
    // Network & SIM
    TelephonyManager tm=(TelephonyManager)getSystemService(TELEPHONY_SERVICE);
    boolean phonePerm=checkSelfPermission(Manifest.permission.READ_PHONE_STATE)==PackageManager.PERMISSION_GRANTED;
    String netType=na(),signal=na();
    if(tm!=null&&phonePerm){
      try{netType=networkTypeName(tm.getDataNetworkType());}catch(Exception ignored){}
      try{
        if(Build.VERSION.SDK_INT>=28){
          SignalStrength ss=tm.getSignalStrength();
          if(ss!=null){int dbm=ss.getCellSignalStrengths().isEmpty()?-999:ss.getCellSignalStrengths().get(0).getDbm();
            if(dbm>-999&&dbm<0)signal=dbm+" dBm";}
        }
      }catch(Exception ignored){}
    }
    page.addView(infoCard(T("الشبكة والشريحة","Network & SIM"),"signal",CY,new String[][]{
      {T("المشغل","Carrier"),orNa(tm==null?"":tm.getNetworkOperatorName())},
      {T("نوع الشبكة","Network type"),phonePerm?netType:T("يحتاج إذن الهاتف","Needs phone permission")},
      {T("الإشارة (مقاسة الآن)","Signal (measured now)"),phonePerm?signal:T("يحتاج إذن الهاتف","Needs phone permission")},
      {T("حالة الشريحة","SIM state"),simStateName(tm==null?-1:tm.getSimState())},
      {"IMS / VoLTE",na()},
    }));
    if(!phonePerm){
      LinearLayout c=card();
      Button b=btn(T("منح إذن الهاتف لعرض الشبكة والإشارة","Grant phone permission for network & signal"),CARD,CY);
      b.setOnClickListener(v->requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE},9));
      c.addView(b);page.addView(c);
    }
  }
  String networkTypeName(int t){
    switch(t){
      case TelephonyManager.NETWORK_TYPE_LTE:return "4G / LTE";
      case TelephonyManager.NETWORK_TYPE_NR:return "5G / NR";
      case TelephonyManager.NETWORK_TYPE_UMTS:case TelephonyManager.NETWORK_TYPE_HSPA:
      case TelephonyManager.NETWORK_TYPE_HSPAP:return "3G";
      case TelephonyManager.NETWORK_TYPE_GPRS:case TelephonyManager.NETWORK_TYPE_EDGE:
      case TelephonyManager.NETWORK_TYPE_GSM:return "2G / GSM";
      case TelephonyManager.NETWORK_TYPE_UNKNOWN:return na();
      default:return String.valueOf(t);
    }
  }
  int networkGen(){
    TelephonyManager tm=(TelephonyManager)getSystemService(TELEPHONY_SERVICE);
    if(tm==null||checkSelfPermission(Manifest.permission.READ_PHONE_STATE)!=PackageManager.PERMISSION_GRANTED)return 0;
    try{int t=tm.getDataNetworkType();
      if(t==TelephonyManager.NETWORK_TYPE_NR)return 5;
      if(t==TelephonyManager.NETWORK_TYPE_LTE)return 4;
      if(t==TelephonyManager.NETWORK_TYPE_UMTS||t==TelephonyManager.NETWORK_TYPE_HSPA||t==TelephonyManager.NETWORK_TYPE_HSPAP)return 3;
      if(t==TelephonyManager.NETWORK_TYPE_GPRS||t==TelephonyManager.NETWORK_TYPE_EDGE||t==TelephonyManager.NETWORK_TYPE_GSM)return 2;
    }catch(Exception ignored){}
    return 0;
  }
  int signalDbm(){
    TelephonyManager tm=(TelephonyManager)getSystemService(TELEPHONY_SERVICE);
    if(tm==null||checkSelfPermission(Manifest.permission.READ_PHONE_STATE)!=PackageManager.PERMISSION_GRANTED)return 0;
    try{if(Build.VERSION.SDK_INT>=28){SignalStrength ss=tm.getSignalStrength();
      if(ss!=null&&!ss.getCellSignalStrengths().isEmpty()){
        int dbm=ss.getCellSignalStrengths().get(0).getDbm();
        return (dbm<=-40&&dbm>=-140)?dbm:0;}}}
    catch(Exception ignored){}
    return 0;
  }

  // ---------- Evaluation ----------
  Logic.EvalIn gatherEval(){
    Logic.EvalIn in=new Logic.EvalIn();
    DisplayMetrics m=metrics();StatFs sf=statFs();Intent bat=batteryIntent();
    in.cores=Runtime.getRuntime().availableProcessors();in.maxGhz=maxGhz();
    in.ramGb=totalRam()/1073741824.0;in.storageGb=sf.getTotalBytes()/1073741824.0;
    in.storageFreePct=sf.getTotalBytes()>0?sf.getAvailableBytes()*100.0/sf.getTotalBytes():0;
    in.widthPx=m.widthPixels;in.heightPx=m.heightPixels;in.refreshHz=Math.round(refreshHz());in.dpi=m.densityDpi;
    in.androidApi=Build.VERSION.SDK_INT;
    in.batteryHealth=bat==null?1:bat.getIntExtra(BatteryManager.EXTRA_HEALTH,1);
    int t=bat==null?-1:bat.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,-1);
    in.batteryTempC=t>=0?t/10.0:0;
    try{BatteryManager bm=(BatteryManager)getSystemService(BATTERY_SERVICE);
      int charge=bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
      int pct=batteryPct();
      if(charge>0&&pct>0)in.batteryCapacityMah=charge/1000.0/(pct/100.0);
    }catch(Exception ignored){}
    in.cameraMp=cameraMp();in.cameraCount=cameraCount();in.hasFlash=hasFlash();
    in.networkGen=networkGen();in.signalDbm=signalDbm();
    return in;
  }
  void evalSection(LinearLayout page){
    String saved=prefs.getString("eval_report","");
    if(evalRunning){
      LinearLayout c=card();c.setGravity(Gravity.CENTER_HORIZONTAL);
      ProgressBar pb=new ProgressBar(this);c.addView(pb);
      c.addView(tv(T("جارٍ قراءة مواصفات هاتفك فعلًا…","Reading your phone's actual specs…"),16,TX,true));
      page.addView(c);return;
    }
    if(saved.isEmpty()){
      LinearLayout c=card();
      c.addView(tv(T("تقييم شامل من قياسات جهازك","Full evaluation from your device's measurements"),18,TX,true));
      c.addView(tv(T("نقرأ المعالج والشاشة والبطارية والكاميرا والاتصال من جهازك، ثم نحسب درجة تقديرية بمعادلات واضحة تظهر مدخلاتها — بلا أرقام جاهزة.",
        "We read CPU, display, battery, camera and connectivity from your device, then compute an estimated score with clear formulas showing their inputs — no canned numbers."),13,MUT,false));
      Button b=btn(T("بدء تقييم الهاتف","Start evaluation"),GN,0xFF06281A);b.setTextSize(16);
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(12),0,0);b.setLayoutParams(lp);
      b.setOnClickListener(v->runEval());c.addView(b);page.addView(c);return;
    }
    // saved report view
    int overall=prefs.getInt("eval_overall",0);
    int[] scores={prefs.getInt("eval_0",0),prefs.getInt("eval_1",0),prefs.getInt("eval_2",0),
                  prefs.getInt("eval_3",0),prefs.getInt("eval_4",0),prefs.getInt("eval_5",0)};
    String[] labels={T("الأداء","Performance"),T("الشاشة","Display"),T("البطارية","Battery"),
                     T("الكاميرا","Camera"),T("الاتصال","Connectivity"),T("القيمة (تقدير)","Value (estimate)")};
    LinearLayout top=card();top.setGravity(Gravity.CENTER_HORIZONTAL);
    RingView ring=new RingView(this,overall);
    top.addView(ring,new LinearLayout.LayoutParams(dp(170),dp(170)));
    top.addView(tv(deviceName(),18,TX,true));
    top.addView(tv(categoryOf(overall),14,CY,true));
    top.addView(tv(T("درجة تقديرية من أرقام هاتفك",
                     "An estimated score from your phone's numbers"),12,MUT,false));
    page.addView(top);
    LinearLayout radarCard=card();radarCard.addView(tv(T("المخطط البياني الشامل","Overall chart"),16,TX,true));
    RadarView radar=new RadarView(this,scores,labels);
    radarCard.addView(radar,new LinearLayout.LayoutParams(-1,dp(300)));
    page.addView(radarCard);
    LinearLayout detail=card();
    detail.addView(tv(T("تفاصيل التقييم — كل درجة ومدخلها الحقيقي","Score details — each score with its real input"),16,TX,true));
    for(int i=0;i<6;i++){
      LinearLayout r=row();r.setPadding(0,dp(8),0,0);
      TextView elab=tv(labels[i],14,TX,true);elab.setMinWidth(dp(96));
      r.addView(elab,new LinearLayout.LayoutParams(0,-2,1));
      r.addView(tv(scores[i]+" / 100",14,scores[i]>=75?GN:CY,true));
      detail.addView(r);
      String input=prefs.getString("eval_in_"+i,"");
      detail.addView(tv(input.isEmpty()?T("أعد التقييم لعرض مدخلات هذه الدرجة","Re-evaluate to show this score's inputs"):input,12,MUT,false));
      ProgressBar pb=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
      pb.setMax(100);pb.setProgress(0);
      pb.setProgressTintList(android.content.res.ColorStateList.valueOf(scores[i]>=75?GN:CY));
      detail.addView(pb,new LinearLayout.LayoutParams(-1,dp(8)));
      ObjectAnimator.ofInt(pb,"progress",0,scores[i]).setDuration(750).start();
    }
    page.addView(detail);
    LinearLayout rep=card();rep.addView(tv(saved,14,TX,false));page.addView(rep);
    LinearLayout warn=card();warn.setBackground(round(BANNER_WARN,AM,18));
    warn.addView(tv(T("ملاحظة بسيطة: هذه الدرجة تقدير من أرقام قرأناها من هاتفك، وليست حكمًا نهائيًا عليه. وإن نقص رقم، مثل سعة البطارية، حسبناه بقيمة متوسطة.",
      "A small note: this score is an estimate from numbers read from your phone, not a final judgement of it. If a number is missing, such as battery capacity, we counted it as average."),12,AM,false));
    page.addView(warn);
    TextView date=tv(T("حُفظ التقرير محليًا: ","Saved locally: ")+prefs.getString("eval_date",""),12,MUT,false);
    date.setGravity(Gravity.CENTER);page.addView(date);
    LinearLayout actions=row();actions.setPadding(dp(14),dp(8),dp(14),dp(8));
    Button again=btn(T("إعادة التقييم","Re-evaluate"),CARD,CY);again.setOnClickListener(v->runEval());
    Button share=btn(T("مشاركة التقرير","Share report"),CARD,GN);
    share.setOnClickListener(v->{
      Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");
      i.putExtra(Intent.EXTRA_TEXT,saved);
      startActivity(Intent.createChooser(i,T("مشاركة التقرير","Share report")));});
    Button copy=btn(T("نسخ","Copy"),CARD,TX);
    copy.setOnClickListener(v->{ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
      cm.setPrimaryClip(ClipData.newPlainText("report",saved));showBanner(T("نُسخ التقرير","Report copied"),0,null);});
    for(Button b:new Button[]{again,share,copy}){
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(3),0,dp(3),0);
      b.setLayoutParams(lp);actions.addView(b);
    }
    page.addView(actions);
  }
  String categoryOf(int s){
    if(s>=85)return T("فئة رائدة","Flagship class");
    if(s>=72)return T("فئة فوق المتوسطة","Upper mid-range");
    if(s>=58)return T("فئة متوسطة","Mid-range");
    if(s>=42)return T("فئة اقتصادية","Budget class");
    return T("فئة أساسية","Entry class");
  }
  void runEval(){
    evalRunning=true;showTabFresh(3);
    bg.execute(()->{try{runEvalWork();}catch(Throwable t){
      ui.post(()->{evalRunning=false;
        showBanner(T("ما اكتمل التقييم الآن. جرّب مرة أخرى.",
          "The evaluation did not finish. Please try again."),1,null);});
    }});
  }
  void runEvalWork(){
      Logic.EvalIn in=gatherEval();
      Logic.EvalOut o=Logic.evaluate(in);
      try{Thread.sleep(900);}catch(Exception ignored){}
      String report=buildReport(in,o);
      String date=new SimpleDateFormat("yyyy/MM/dd HH:mm",Locale.US).format(new Date());
      String[] inputs=evalInputs(in);
      SharedPreferences.Editor ed=prefs.edit();
      for(int i=0;i<6;i++)ed.putString("eval_in_"+i,inputs[i]);
      ed.putString("eval_report",report).putString("eval_date",date)
        .putInt("eval_overall",o.overall)
        .putInt("eval_0",o.performance).putInt("eval_1",o.display).putInt("eval_2",o.battery)
        .putInt("eval_3",o.camera).putInt("eval_4",o.connectivity).putInt("eval_5",o.value).apply();
      ui.post(()->{evalRunning=false;if(tab==3)showTabFresh(3);});
  }
  String[] evalInputs(Logic.EvalIn in){
    return new String[]{
      T("المدخلات: ","Inputs: ")+in.cores+T(" أنوية"," cores")
        +(in.maxGhz>0?" · "+String.format(Locale.US,"%.2f GHz",in.maxGhz):"")
        +" · RAM "+T("مقاس ","measured ")+String.format(Locale.US,"%.1f GiB",in.ramGb)
        +" ≈"+Logic.nominalRamGb((long)(in.ramGb*1073741824.0))+" GB"
        +" · "+T("تخزين مقاس ","storage measured ")+String.format(Locale.US,"%.0f GiB",in.storageGb)
        +" ≈"+Logic.nominalStorageGb((long)(in.storageGb*1073741824.0))+" GB"
        +" ("+String.format(Locale.US,"%.0f%%",in.storageFreePct)+T(" متاح"," free")+")"
        +" · Android API "+in.androidApi,
      T("المدخلات: ","Inputs: ")+in.widthPx+"×"+in.heightPx+" · "+in.refreshHz+"Hz · "+in.dpi+" dpi",
      T("المدخلات: ","Inputs: ")+(in.batteryCapacityMah>0?"≈ "+Math.round(in.batteryCapacityMah)+" mAh "
          +T("(تقدير من عداد الشحن)","(estimate from charge counter)")
          :T("السعة غير متاحة — حُسبت بقيمة محايدة","capacity unavailable — counted neutrally"))
        +" · "+T("الصحة ","health ")+(in.batteryHealth==2?T("جيدة","good"):String.valueOf(in.batteryHealth))
        +(in.batteryTempC>0?" · "+String.format(Locale.US,"%.1f°C",in.batteryTempC):""),
      T("المدخلات: ","Inputs: ")+(in.cameraMp>0?"≈ "+Math.round(in.cameraMp)+" MP "
          +T("(تقريبي من مصفوفة الحساس)","(approx. from sensor array)"):T("الدقة غير متاحة","resolution unavailable"))
        +" · "+in.cameraCount+T(" كاميرات"," cameras")+(in.hasFlash?T(" · فلاش"," · flash"):""),
      T("المدخلات: ","Inputs: ")+(in.networkGen>0?in.networkGen+"G":T("جيل الشبكة غير متاح — قيمة محايدة","network gen unavailable — neutral"))
        +(in.signalDbm!=0?" · "+in.signalDbm+" dBm":T(" · الإشارة غير متاحة"," · signal unavailable")),
      T("تقدير من الأداء والشاشة وحجم الذاكرة والتخزين — لا سعر سوق حقيقي",
        "Estimate from performance, display, RAM and storage size — not a real market price")};
  }
  String buildReport(Logic.EvalIn in,Logic.EvalOut o){
    StringBuilder s=new StringBuilder();
    s.append(T("تقييم هاتف ","Phone evaluation: ")).append(deviceName()).append(" — ")
     .append(o.overall).append("/100 (").append(categoryOf(o.overall)).append(")\n");
    s.append(T("المعالج: ","Chipset: ")).append(chipLabel())
     .append(" · RAM ").append(T("مقاس ","measured "))
     .append(String.format(Locale.US,"%.1f GiB",in.ramGb))
     .append(" ≈").append(Logic.nominalRamGb((long)(in.ramGb*1073741824.0))).append(" GB")
     .append(" · ").append(T("تخزين مقاس ","storage measured "))
     .append(String.format(Locale.US,"%.0f GiB",in.storageGb))
     .append(" ≈").append(Logic.nominalStorageGb((long)(in.storageGb*1073741824.0))).append(" GB")
     .append(" · ").append(in.widthPx).append("×").append(in.heightPx).append(" ").append(in.refreshHz).append("Hz\n\n");
    List<String> strong=new ArrayList<>(),weak=new ArrayList<>();
    if(in.refreshHz>=90)strong.add(T("شاشة "+in.refreshHz+" هرتز",""+in.refreshHz+"Hz display"));
    if(in.ramGb>=7.5)strong.add(T("ذاكرة مقاسة "+String.format(Locale.US,"%.1f",in.ramGb)+" GiB (اسمية تقريبية "+Logic.nominalRamGb((long)(in.ramGb*1073741824.0))+" GB)","Measured "+String.format(Locale.US,"%.1f",in.ramGb)+" GiB RAM (nominal approx. "+Logic.nominalRamGb((long)(in.ramGb*1073741824.0))+" GB)"));
    if(in.storageGb>=200)strong.add(T("تخزين واسع مقاس "+String.format(Locale.US,"%.0f",in.storageGb)+" GiB (اسمي تقريبي "+Logic.nominalStorageGb((long)(in.storageGb*1073741824.0))+" GB)","Large measured "+String.format(Locale.US,"%.0f",in.storageGb)+" GiB storage (nominal approx. "+Logic.nominalStorageGb((long)(in.storageGb*1073741824.0))+" GB)"));
    if(o.performance>=70)strong.add(T("أداء قوي للمهام اليومية والألعاب المتوسطة","Strong performance for daily tasks & mid gaming"));
    if(in.cameraMp>=48)strong.add(T("كاميرا رئيسية ≈ "+Math.round(in.cameraMp)+" ميجابكسل (تقريبي من الحساس)",""+Math.round(in.cameraMp)+"MP main camera (from sensor)"));
    if(in.networkGen>=4)strong.add(T("اتصال "+in.networkGen+"G",""+in.networkGen+"G connectivity"));
    if(in.storageFreePct<8)weak.add(T("التخزين شبه ممتلئ ("+String.format(Locale.US,"%.0f",in.storageFreePct)+"% متاح) — حرّر مساحة","Storage nearly full ("+String.format(Locale.US,"%.0f",in.storageFreePct)+"% free) — free up space"));
    if(in.batteryTempC>=42)weak.add(T("حرارة بطارية مرتفعة الآن ("+String.format(Locale.US,"%.0f",in.batteryTempC)+"°)","Battery hot right now ("+String.format(Locale.US,"%.0f",in.batteryTempC)+"°)"));
    if(in.androidApi<=31)weak.add(T("نظام Android أقدم — تحديثات أمان أقل","Older Android — fewer security updates"));
    if(o.camera<60)weak.add(T("كاميرا متواضعة مقارنة بالفئة","Modest camera for its class"));
    if(in.networkGen>0&&in.networkGen<=2)weak.add(T("الشبكة الحالية "+in.networkGen+"G فقط","Current network is only "+in.networkGen+"G"));
    if(strong.isEmpty())strong.add(T("توازن عام بلا نقطة ضعف صارخة","Balanced overall, no glaring weakness"));
    if(weak.isEmpty())weak.add(T("لا نقاط ضعف واضحة من القياسات الحالية","No clear weaknesses in current readings"));
    s.append(T("نقاط القوة:\n","Strengths:\n"));
    for(String x:strong)s.append("✓ ").append(x).append("\n");
    s.append(T("\nنقاط الضعف:\n","Weaknesses:\n"));
    for(String x:weak)s.append("• ").append(x).append("\n");
    s.append("\n").append(T("الأنسب لـ: ","Best for: "))
     .append(o.overall>=72?T("أداء سلس وشاشة سريعة في فئته السعرية","Smooth performance and a fast display in its price class")
       :o.overall>=55?T("الاستخدام اليومي والتواصل بثبات","Stable daily use and communication")
       :T("المهام الأساسية والمكالمات والتواصل الخفيف","Basic tasks, calls and light communication")).append("\n");
    s.append(T("نصيحة: ","Tip: "))
     .append(in.storageFreePct<15?T("حرّر مساحة تخزين لتحسين السلاسة فورًا.","Free storage space to improve smoothness right away.")
       :T("أبقِ الحماية مفعّلة على التطبيقات الثقيلة لتوفير البيانات.","Keep protection on for heavy apps to save data.")).append("\n");
    s.append(T("\nدرجة تقديرية محسوبة من قياسات الجهاز أعلاه، وميجابكسل الكاميرا تقريبي من مصفوفة الحساس، ودرجة القيمة تقدير لا سعر سوق.\n","\nEstimated score computed from the device measurements above; camera MP is approx. from the sensor array and Value is an estimate, not a market price.\n"));
    s.append("— My Phone");
    return s.toString();
  }
  class RingView extends View{
    final int score;float frac=0f;
    RingView(Context c,int s){super(c);score=s;
      ValueAnimator a=ValueAnimator.ofFloat(0f,1f);a.setDuration(900);
      a.addUpdateListener(v->{frac=(Float)v.getAnimatedValue();invalidate();});a.start();}
    protected void onDraw(Canvas cv){
      float w=getWidth(),h=getHeight(),r=Math.min(w,h)/2-dp(14);
      Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(14));p.setStrokeCap(Paint.Cap.ROUND);
      p.setColor(CARD2);cv.drawCircle(w/2,h/2,r,p);
      p.setColor(CY);cv.drawArc(w/2-r,h/2-r,w/2+r,h/2+r,-90,360f*score/100*frac,false,p);
      Paint t=new Paint(Paint.ANTI_ALIAS_FLAG);t.setColor(TX);t.setTextAlign(Paint.Align.CENTER);
      t.setTextSize(dp(44));t.setTypeface(Typeface.DEFAULT_BOLD);
      cv.drawText(String.valueOf(Math.round(score*frac)),w/2,h/2+dp(8),t);
      t.setTextSize(dp(15));t.setColor(MUT);cv.drawText("/ 100",w/2,h/2+dp(32),t);
    }
  }
  class RadarView extends View{
    final int[] scores;final String[] labels;float frac=0f;
    RadarView(Context c,int[] s,String[] l){super(c);scores=s;labels=l;
      ValueAnimator a=ValueAnimator.ofFloat(0f,1f);a.setDuration(900);
      a.addUpdateListener(v->{frac=(Float)v.getAnimatedValue();invalidate();});a.start();}
    protected void onDraw(Canvas cv){
      float cx=getWidth()/2f,cy=getHeight()/2f+dp(6),R=Math.min(cx,cy)-dp(44);
      Paint grid=new Paint(Paint.ANTI_ALIAS_FLAG);grid.setStyle(Paint.Style.STROKE);grid.setColor(LINE);grid.setStrokeWidth(dp(1));
      Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG);fill.setColor(0x5538E1FF);fill.setStyle(Paint.Style.FILL);
      Paint line=new Paint(Paint.ANTI_ALIAS_FLAG);line.setStyle(Paint.Style.STROKE);line.setColor(CY);line.setStrokeWidth(dp(2));
      Paint dot=new Paint(Paint.ANTI_ALIAS_FLAG);dot.setColor(GN);
      Paint txt=new Paint(Paint.ANTI_ALIAS_FLAG);txt.setColor(TX);txt.setTextSize(dp(12));txt.setTextAlign(Paint.Align.CENTER);
      for(int ring=1;ring<=4;ring++){
        Path path=new Path();
        for(int i=0;i<6;i++){double a=-Math.PI/2+i*Math.PI/3;
          float x=cx+(float)(Math.cos(a)*R*ring/4),y=cy+(float)(Math.sin(a)*R*ring/4);
          if(i==0)path.moveTo(x,y);else path.lineTo(x,y);}
        path.close();cv.drawPath(path,grid);
      }
      Path poly=new Path();
      for(int i=0;i<6;i++){double a=-Math.PI/2+i*Math.PI/3;
        float x=cx+(float)(Math.cos(a)*R*scores[i]/100*frac),y=cy+(float)(Math.sin(a)*R*scores[i]/100*frac);
        if(i==0)poly.moveTo(x,y);else poly.lineTo(x,y);}
      poly.close();cv.drawPath(poly,fill);cv.drawPath(poly,line);
      for(int i=0;i<6;i++){double a=-Math.PI/2+i*Math.PI/3;
        float x=cx+(float)(Math.cos(a)*R*scores[i]/100*frac),y=cy+(float)(Math.sin(a)*R*scores[i]/100*frac);
        cv.drawCircle(x,y,dp(4),dot);
        float lx=cx+(float)(Math.cos(a)*(R+dp(24))),ly=cy+(float)(Math.sin(a)*(R+dp(24)));
        cv.drawText(labels[i]+" "+scores[i],lx,ly+dp(4),txt);}
    }
  }
  @Override public void onRequestPermissionsResult(int req,String[] perms,int[] res){
    super.onRequestPermissionsResult(req,perms,res);
    if(req==9&&tab==3)showTabFresh(3);
  }

  // ---------- v1.6: per-app settings, profiles, permissions, backup, look ----------
}
