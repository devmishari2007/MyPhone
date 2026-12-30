package com.defha.waffirha.ui;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Config;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import com.defha.waffirha.MyPhoneApp;
import com.defha.waffirha.R;
import com.defha.waffirha.core.Logic;
import com.defha.waffirha.core.RuleLogic;
import com.defha.waffirha.data.Store;
import com.defha.waffirha.protection.BlockVpnService;
import com.defha.waffirha.protection.Guard;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;







/**
 * Shared UI foundation: theme palette, view factories, icons,
 * bottom sheets, banners and the activity lifecycle. Screen-specific
 * code lives in the subclasses, one concern per file.
 */
public abstract class UiBaseActivity extends Activity {
  // theme palette: mutable, set in onCreate (dark / light / system).
  static int BG=0xFF07111F,CARD=0xFF0E1D33,CARD2=0xFF12263F,LINE=0xFF1E3A5C,TX=0xFFF2F7FF,MUT=0xFF9DB4CC,
    CY=0xFF38E1FF,LI=0xFFB6F09C,GN=0xFF2EE59D,RD=0xFFFF6B7A,AM=0xFFFFC24B,PU=0xFFB18CFF;
  static int HERO1=0xFF0E3550,HERO2=0xFF0A1E33,HERO_LINE=0xFF1E6A8C,CHIP_BG=0xFF0A2438,
    BADGE_BLOCK_BG=0xFF33141C,BADGE_ALLOW_BG=0xFF0C2E22,BANNER_WARN=0xFF2A210C,
    NAV_BG=0xFF0A1830,DRAWER1=0xFF0E2242,DRAWER2=0xFF0A1830;
  boolean darkTheme=true; boolean systemDark=false; float fontScaleF=1f;
  void applyPalette(){
    // A light gradient needs light cards/text and a dark gradient dark
    // ones, whatever the theme pref says; photo/default follow the theme.
    if(prefs!=null){
      String bc=bgChoice();
      if(!bc.equals("default")&&!bc.equals("photo"))darkTheme=!Logic.bgIsLight(bc);
      else darkTheme=RuleLogic.resolveDark(prefs.getString("theme","system"),systemDark);
    }
    if(darkTheme){
      BG=0xFF07111F;CARD=0xFF0E1D33;CARD2=0xFF12263F;LINE=0xFF1E3A5C;TX=0xFFF2F7FF;MUT=0xFF9DB4CC;
      CY=0xFF38E1FF;LI=0xFFB6F09C;GN=0xFF2EE59D;RD=0xFFFF6B7A;AM=0xFFFFC24B;PU=0xFFB18CFF;
      HERO1=0xFF0E3550;HERO2=0xFF0A1E33;HERO_LINE=0xFF1E6A8C;CHIP_BG=0xFF0A2438;
      BADGE_BLOCK_BG=0xFF33141C;BADGE_ALLOW_BG=0xFF0C2E22;BANNER_WARN=0xFF2A210C;
      NAV_BG=0xFF0A1830;DRAWER1=0xFF0E2242;DRAWER2=0xFF0A1830;
    }else{
      BG=0xFFF4F7FC;CARD=0xFFFFFFFF;CARD2=0xFFEEF4FB;LINE=0xFFD3DEEC;TX=0xFF10233B;MUT=0xFF5A6E86;
      CY=0xFF0284C7;LI=0xFF65A30D;GN=0xFF059669;RD=0xFFDC2645;AM=0xFFD97706;PU=0xFF7C3AED;
      HERO1=0xFFD6F0FF;HERO2=0xFFEFF8FF;HERO_LINE=0xFF9CC8E8;CHIP_BG=0xFFE3F0FA;
      BADGE_BLOCK_BG=0xFFFFE1E6;BADGE_ALLOW_BG=0xFFD9F5E7;BANNER_WARN=0xFFFFF3D6;
      NAV_BG=0xFFFFFFFF;DRAWER1=0xFFFFFFFF;DRAWER2=0xFFEEF4FB;
    }
    badgeBlockedBg=null;badgeAllowedBg=null;iconPlaceholder=null;
    // over a chosen background the cards go slightly translucent so
    // it shows through, while text stays readable.
    if(prefs!=null&&!"default".equals(bgChoice())){
      int a=darkTheme?0xE6000000:0xF2000000;
      CARD=(CARD&0x00FFFFFF)|a; CARD2=(CARD2&0x00FFFFFF)|a;
      NAV_BG=(NAV_BG&0x00FFFFFF)|(darkTheme?0xE6000000:0xF2000000);
    }
  }
  // appearance applies to EVERY surface in the same moment.
  // The old path rebuilt only the tab content, so the bottom nav, the
  // title and the menu button kept the previous theme until the user
  // left and came back. Now the whole shell is rebuilt centrally,
  // preserving tab, scroll positions, data-list place and protection.
  void applyWindowBars(){
    String choice=prefs==null?"default":bgChoice();
    int status=(choice.equals("default")||choice.equals("photo")||bgGradient(choice)==null)
      ?BG:bgGradient(choice)[0];
    getWindow().setStatusBarColor(status);
    getWindow().setNavigationBarColor(NAV_BG);
    int flags=darkTheme?0:(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
      |View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    getWindow().getDecorView().setSystemUiVisibility(flags);
    getWindow().setBackgroundDrawable(new ColorDrawable(BG));
  }
  void rebuildUiInstant(){
    saveScroll();
    int curTab=tab;
    boolean drawerWasOpen=drawerOpen();
    if(storageOverlay!=null)closeStorageScreen();
    applyPalette();
    fontScaleF=RuleLogic.fontScale(prefs.getString("font","normal"));
    for(int i=0;i<4;i++){tabCache[i]=null;tabScrolls[i]=null;}
    drawerOverlay=null;drawerPanel=null;drawerDim=null;drawerProgress=0f;
    bannerHost=null;
    buildShell();          // top bar, title, menu, bottom nav, drawer
    applyWindowBars();
    showTab(curTab);       // content + nav items, scroll restored
    if(drawerWasOpen)setDrawerProgress(1f);
    refreshPill();
    try{Store.refreshWidgets(this);}catch(Throwable ignored){}
  }
  @Override public void onConfigurationChanged(
      android.content.res.Configuration newConfig){
    super.onConfigurationChanged(newConfig);
    boolean nowDark=(newConfig.uiMode
      &android.content.res.Configuration.UI_MODE_NIGHT_MASK)
      ==android.content.res.Configuration.UI_MODE_NIGHT_YES;
    if(nowDark!=systemDark){
      systemDark=nowDark;
      // "System" theme follows the phone live, no restart needed.
      if(prefs!=null&&"system".equals(prefs.getString("theme","system"))
          &&(bgChoice().equals("default")||bgChoice().equals("photo")))
        rebuildUiInstant();
    }
  }
  SharedPreferences prefs; boolean ar=true; int tab=0, deviceSection=0; // 0 home 1 data 2 system 3 device
  FrameLayout root; LinearLayout contentHost, bottomNav, bannerHost; TextView titleTv; Button protectPill;
  long lastReadMs=0; ProgressBar loadBar;
  // tab views are cached and scroll positions saved, so no press or
  // result ever rebuilds a tab and throws the user back to the top.
  final View[] tabCache=new View[4];
  final ScrollView[] tabScrolls=new ScrollView[4];
  final int[] scrollY=new int[4];
  ScrollView currentScroll=null;
  int bannerToken=0;
  List<Logic.AppItem> apps=new ArrayList<>(); boolean appsLoaded=false, usageAccess=false;
  String query="", filter="all", sortMode="activity";
  // icons are small cached bitmaps loaded off the UI thread.
  final Map<String,Bitmap> iconCache=new java.util.concurrent.ConcurrentHashMap<>();
  final Set<String> iconLoading=java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<>());
  Bitmap iconPlaceholder=null; Drawable badgeBlockedBg=null,badgeAllowedBg=null;
  final ExecutorService iconBg=Executors.newFixedThreadPool(3);
  final ExecutorService dataBg=Executors.newSingleThreadExecutor();
  int dataReqToken=0; int searchDebounceToken=0;
  View storageOverlay=null; LinearLayout storageBody=null; TextView storageStatusTv=null;
  ListView appList; BaseAdapter adapter; TextView countsTv; Button blockBtn,allowBtn;
  boolean evalRunning=false;
  Runnable bannerDismissAction=null;
  // In-place update refs: states refresh without rebuilding tabs.
  TextView homeStatusTv,homeBlockedTv,homeUsageTv,homeUsageSplitTv; Button homeToggleBtn;
  // live ring tiles + background
  MiniRing[] homeRings=new MiniRing[4]; TextView[] homeRingVals=new TextView[4];
  TextView[] homeRingSubs=new TextView[4]; TextView homeReadTv;
  ImageView bgImage; View bgDimView; Bitmap bgPhotoBmp=null; int bgLoadToken=0;
  String bgChoice(){return Logic.validBgChoice(prefs==null?"default":prefs.getString("bg_choice","default"));}
  LinearLayout homeBlockedHost,homeProfilesHost;
  Button dataGlobalBtn,filterBtn,sortBtn;
  ToggleView sysSyncToggle; TextView sysSyncStateTv,sysProtectStateTv,sysUsageTv,sysCacheTv;
  Button sysProtectBtn;
  // system catalog UI state
  String sysQuery="",sysGroup="all";
  LinearLayout sysListHost,sysInstantHost,sysChipHost; TextView sysCountTv;
  final Map<String,Button> sysChips=new HashMap<>();
  final ExecutorService bg=Executors.newSingleThreadExecutor();
  final Handler ui=new Handler(Looper.getMainLooper());

  String T(String a,String e){return ar?a:e;}
  int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
  GradientDrawable round(int color,int stroke,float r){
    GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(r));
    if(stroke!=0)g.setStroke(dp(1),stroke);return g;
  }
  GradientDrawable grad(int c1,int c2,int stroke,float r){
    GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{c1,c2});
    g.setCornerRadius(dp(r));if(stroke!=0)g.setStroke(dp(1),stroke);return g;
  }
  Drawable ripple(Drawable content,float r){
    // content is NEVER null (some OEM ROMs crash drawing a
    // null-content RippleDrawable); transparent rounded content instead.
    if(content==null){GradientDrawable t=new GradientDrawable();
      t.setColor(Color.TRANSPARENT);t.setCornerRadius(dp(r));content=t;}
    GradientDrawable mask=new GradientDrawable();mask.setColor(0xFFFFFFFF);mask.setCornerRadius(dp(r));
    return new RippleDrawable(android.content.res.ColorStateList.valueOf(0x6638E1FF),content,mask);
  }
  // Own drawn toggle (no system Switch / ROM theme dependency).
  class ToggleView extends View{
    boolean on; final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    ToggleView(boolean on){super(UiBaseActivity.this);this.on=on;
      setContentDescription(on?"on":"off");}
    void setOn(boolean v){on=v;setContentDescription(v?"on":"off");invalidate();}
    protected void onMeasure(int w,int h){setMeasuredDimension(dp(54),dp(32));}
    protected void onDraw(Canvas c){
      float W=getWidth(),H=getHeight(),r=H/2f;
      paint.setColor(on?BADGE_ALLOW_BG:LINE);
      c.drawRoundRect(0,0,W,H,r,r,paint);
      paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(1));
      paint.setColor(on?GN:LINE);c.drawRoundRect(dp(1),dp(1),W-dp(1),H-dp(1),r,r,paint);
      paint.setStyle(Paint.Style.FILL);paint.setColor(on?GN:MUT);
      float kr=r-dp(4),cx=on?W-r:r;
      c.drawCircle(cx,H/2f,kr,paint);
    }
  }
  // Own drawn checkbox (no system CheckBox / ROM theme dependency).
  TextView checkView(boolean checked){
    TextView t=tv(checked?"✓":"",15,0xFF06281A,true);
    t.setGravity(Gravity.CENTER);
    t.setBackground(checked?round(GN,GN,8):round(Color.TRANSPARENT,LINE,8));
    t.setLayoutParams(new LinearLayout.LayoutParams(dp(30),dp(30)));
    return t;
  }
  void updateCheck(TextView t,boolean checked){
    t.setText(checked?"✓":"");
    t.setBackground(checked?round(GN,GN,8):round(Color.TRANSPARENT,LINE,8));
  }
  // Async app icon: placeholder instantly, bitmap cached at display size,
  // and a recycled row never receives another app's icon (tag check).
  void loadIconAsync(final ImageView iv,final String pkg){
    iv.setTag(pkg);
    Bitmap cached=iconCache.get(pkg);
    if(cached!=null){iv.setImageBitmap(cached);return;}
    if(iconPlaceholder==null){
      iconPlaceholder=Bitmap.createBitmap(Math.max(1,dp(42)),Math.max(1,dp(42)),Bitmap.Config.ARGB_8888);
      Canvas c=new Canvas(iconPlaceholder);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
      p.setColor(CHIP_BG);c.drawRoundRect(0,0,iconPlaceholder.getWidth(),iconPlaceholder.getHeight(),dp(10),dp(10),p);
    }
    iv.setImageBitmap(iconPlaceholder);
    if(!iconLoading.add(pkg))return;
    iconBg.execute(()->{
      Bitmap bmp=null;
      try{
        Drawable d=getPackageManager().getApplicationIcon(pkg);
        int size=Math.max(1,dp(42));
        bmp=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(bmp);d.setBounds(0,0,size,size);d.draw(c);
      }catch(Throwable ignored){}
      iconLoading.remove(pkg);
      if(bmp!=null){
        iconCache.put(pkg,bmp);
        final Bitmap fb=bmp;
        ui.post(()->{if(pkg.equals(iv.getTag()))iv.setImageBitmap(fb);});
      }
    });
  }
  String errDetails(Throwable e){return Logic.stackTraceString(e);}
  void safeRun(String where,Runnable r){
    try{r.run();}
    catch(Throwable e){
      showBanner(T("صارت مشكلة صغيرة في "+where+". التطبيق ما زال مفتوحًا، ويمكنك نسخ التفاصيل إن حبيت.",
                   "Something small went wrong in "+where+". The app is still open; copy the details if you like."),1,errDetails(e));}
  }
  void pressScale(final View v){
    v.setOnTouchListener((view,ev)->{
      if(ev.getAction()==MotionEvent.ACTION_DOWN)view.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start();
      else if(ev.getAction()==MotionEvent.ACTION_UP||ev.getAction()==MotionEvent.ACTION_CANCEL)
        view.animate().scaleX(1f).scaleY(1f).setDuration(140).start();
      return false;});
  }
  TextView tv(String s,float sp,int color,boolean bold){
    TextView t=new TextView(this);t.setText(s);t.setTextSize(sp*fontScaleF);t.setTextColor(color);
    if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);t.setLineSpacing(dp(2),1f);return t;
  }
  Button btn(String s,int bgc,int fg){
    Button b=new Button(this);b.setText(s);b.setTextColor(fg);b.setTextSize(14*fontScaleF);b.setAllCaps(false);
    Drawable bg;
    if(bgc==GN)bg=grad(0xFF1ED598,LI,0,16);
    else if(bgc==RD)bg=grad(0xFFFF8291,RD,0,16);
    else if(bgc==CY)bg=grad(CY,0xFF7CF2FF,0,16);
    else if(bgc==CARD||bgc==CARD2)bg=grad(CARD2,CARD,LINE,16);
    else bg=grad(bgc,bgc,0,16);
    b.setBackground(ripple(bg,16));
    b.setPadding(dp(14),dp(10),dp(14),dp(10));b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));
    b.setElevation(dp(2));pressScale(b);return b;
  }
  LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
  LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
  LinearLayout card(){
    LinearLayout l=col();l.setBackground(grad(CARD2,CARD,LINE,22));
    // no foreground ripple on cards (suspect on OEM ROMs);
    // clickable cards get ripple as their background instead.
    l.setPadding(dp(16),dp(14),dp(16),dp(14));l.setElevation(dp(3));
    LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(dp(14),dp(6),dp(14),dp(6));l.setLayoutParams(p);return l;
  }
  void add(LinearLayout parent,View v){parent.addView(v);}
  void toast(String s){showBanner(s,2,null);}
  void haptic(){try{root.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);}catch(Exception ignored){}}
  String nowTime(){return new SimpleDateFormat("HH:mm:ss",Locale.US).format(new Date(lastReadMs>0?lastReadMs:System.currentTimeMillis()));}
  // Floating result banner (success=0 error=1 info=2 warn=3): overlays the
  // content instead of pushing layout, auto-dismisses, close button always.
  // Banners carrying copyable details stay until dismissed.
  void showBanner(String msg,int kind,String details){
    final int token=++bannerToken;
    bannerDismissAction=null;
    if(bannerHost==null){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();return;}
    bannerHost.removeAllViews();
    int bgc=kind==0?BADGE_ALLOW_BG:kind==1?BADGE_BLOCK_BG:kind==3?BANNER_WARN:CHIP_BG;
    int fg=kind==0?GN:kind==1?RD:kind==3?AM:CY;
    LinearLayout b=row();b.setBackground(grad(bgc,CARD,fg,18));b.setPadding(dp(14),dp(10),dp(10),dp(10));
    b.setElevation(dp(10));
    TextView t=tv(msg,13,TX,true);
    b.addView(t,new LinearLayout.LayoutParams(0,-2,1));
    if(details!=null&&!details.isEmpty()){
      Button cp=btn(T("نسخ التفاصيل","Copy details"),CARD,CY);cp.setTextSize(12);cp.setMinHeight(dp(40));cp.setMinimumHeight(dp(40));
      cp.setOnClickListener(v->{ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("details",details));
        Toast.makeText(this,T("نُسخت التفاصيل","Details copied"),Toast.LENGTH_SHORT).show();});
      b.addView(cp);
    }
    Button x=btn("✕",CARD,MUT);x.setTextSize(13);x.setMinHeight(dp(40));x.setMinimumHeight(dp(40));
    x.setOnClickListener(v->dismissBanner(token));b.addView(x);
    bannerHost.addView(b,new LinearLayout.LayoutParams(-1,-2));
    b.setAlpha(0f);b.setTranslationY(-dp(10));
    b.animate().alpha(1f).translationY(0).setDuration(240).start();
    if(kind==0)haptic();
    if(details==null||details.isEmpty())
      ui.postDelayed(()->{if(token==bannerToken)dismissBanner(token);},4500);
  }
  void dismissBanner(int token){
    if(token!=bannerToken)return;
    bannerToken++;
    if(bannerHost!=null)bannerHost.removeAllViews();
    if(bannerDismissAction!=null){Runnable a=bannerDismissAction;bannerDismissAction=null;a.run();}
  }
  // Icon chips: an HD vector icon inside a tinted rounded square beside
  // its label, one size/place everywhere (cards, lists, drawer, nav).
  static String glyphKind(String glyph){
    if(glyph==null)return "info";
    switch(glyph){
      case "◉":case "◎":return "shield";
      case "⚙":return "gear";
      case "★":return "star";
      case "▣":case "▭":return "display";
      case "▦":return "apps";
      case "▤":return "storage";
      case "▰":return "battery";
      case "☰":return "menu";
      case "⌁":return "signal";
      case "ⓘ":return "info";
      case "⇄":return "sync";
      case "✕":return "trash";
      case "▥":return "chart";
      case "▶":return "play";
      case "♪":return "sound";
      case "…":return "dots";
      default:return "info";
    }
  }
  // real HD icons bundled offline as vector drawables — Material
  // Symbols (Google, Apache-2.0) for the interface and Simple Icons
  // (CC0-1.0) for WhatsApp/Telegram/Instagram/YouTube brand marks.
  // Sources and licences are listed in the legal notices (About).
  // No hand-drawn Canvas icons remain.
  static int iconRes(String kind){
    switch(kind==null?"info":kind){
        case "home":return R.drawable.ic_home;
        case "shield":return R.drawable.ic_shield;
        case "admin":return R.drawable.ic_admin;
        case "lock":return R.drawable.ic_lock;
        case "gear":return R.drawable.ic_gear;
        case "tools":return R.drawable.ic_tools;
        case "star":return R.drawable.ic_star;
        case "device":return R.drawable.ic_device;
        case "display":return R.drawable.ic_display;
        case "data":return R.drawable.ic_data;
        case "chart":return R.drawable.ic_chart;
        case "signal":return R.drawable.ic_signal;
        case "wifi":return R.drawable.ic_wifi;
        case "hotspot":return R.drawable.ic_hotspot;
        case "storage":return R.drawable.ic_storage;
        case "folder":return R.drawable.ic_folder;
        case "battery":return R.drawable.ic_battery;
        case "info":return R.drawable.ic_info;
        case "menu":return R.drawable.ic_menu;
        case "sync":return R.drawable.ic_sync;
        case "refresh":return R.drawable.ic_refresh;
        case "backup":return R.drawable.ic_backup;
        case "trash":return R.drawable.ic_trash;
        case "apps":return R.drawable.ic_apps;
        case "bell":return R.drawable.ic_bell;
        case "clock":return R.drawable.ic_clock;
        case "alarm":return R.drawable.ic_alarm;
        case "moon":return R.drawable.ic_moon;
        case "eye":return R.drawable.ic_eye;
        case "person":return R.drawable.ic_person;
        case "camera":return R.drawable.ic_camera;
        case "mic":return R.drawable.ic_mic;
        case "pin":return R.drawable.ic_pin;
        case "sound":return R.drawable.ic_sound;
        case "play":return R.drawable.ic_play;
        case "dots":return R.drawable.ic_dots;
        case "bluetooth":return R.drawable.ic_bluetooth;
        case "plane":return R.drawable.ic_plane;
        case "globe":return R.drawable.ic_globe;
        case "language":return R.drawable.ic_language;
        case "nfc":return R.drawable.ic_nfc;
        case "cast":return R.drawable.ic_cast;
        case "code":return R.drawable.ic_code;
        case "keyboard":return R.drawable.ic_keyboard;
        case "layers":return R.drawable.ic_layers;
        case "edit":return R.drawable.ic_edit;
        case "download":return R.drawable.ic_download;
        case "access":return R.drawable.ic_access;
        case "palette":return R.drawable.ic_palette;
        case "appearance":return R.drawable.ic_appearance;
        case "call":return R.drawable.ic_call;
        case "sms":return R.drawable.ic_sms;
        case "photos":return R.drawable.ic_photos;
        case "contacts":return R.drawable.ic_contacts;
        case "temp":return R.drawable.ic_temp;
        case "check":return R.drawable.ic_check;
        case "channel":return R.drawable.ic_social_telegram;
        case "whatsapp":return R.drawable.ic_social_whatsapp;
        case "telegram":return R.drawable.ic_social_telegram;
        case "instagram":return R.drawable.ic_social_instagram;
        case "youtube":return R.drawable.ic_social_youtube;
        case "github":return R.drawable.ic_social_github;
        case "close":return R.drawable.ic_close;
        case "search":return R.drawable.ic_search;
        case "copy":return R.drawable.ic_copy;
        case "open":return R.drawable.ic_open;
        case "chevron":return R.drawable.ic_chevron;
        case "sun":return R.drawable.ic_sun;
        case "font":return R.drawable.ic_font;
        case "privacy":return R.drawable.ic_privacy;
        case "about":return R.drawable.ic_about;
        case "uninstall":return R.drawable.ic_uninstall;
        case "profile":return R.drawable.ic_profile;
        case "schedule":return R.drawable.ic_schedule;
        case "limit":return R.drawable.ic_limit;
        case "widget":return R.drawable.ic_widget;
        case "tile":return R.drawable.ic_tile;
        case "report":return R.drawable.ic_report;
        default:return R.drawable.ic_info;
    }
  }
  static boolean isSocialKind(String k){
    return "whatsapp".equals(k)||"telegram".equals(k)||"instagram".equals(k)
      ||"youtube".equals(k)||"channel".equals(k)||"github".equals(k);
  }
  class IconView extends ImageView{
    String kind;int color;boolean filled;
    IconView(String kind,int color){super(UiBaseActivity.this);
      setScaleType(ScaleType.FIT_CENTER);setIcon(kind,color,false);}
    void setIcon(String k,int c,boolean f){kind=k;color=c;filled=f;
      setImageResource(iconRes(k));
      // the developer's own circular HD social icons keep their
      // full official colours — never tinted (tinting made WhatsApp an
      // empty green square on his phone).
      if(isSocialKind(k))clearColorFilter();else setColorFilter(c);}
  }
  // Small live ring for the Home tiles; animates when the value changes.
  class MiniRing extends View{
    float frac=0f;int color=CY;
    MiniRing(){super(UiBaseActivity.this);}
    void setFraction(float f,int col){
      color=col;final float from=frac,to=Math.max(0,Math.min(1,f));
      if(Math.abs(to-from)<0.005f){frac=to;invalidate();return;}
      ValueAnimator a=ValueAnimator.ofFloat(from,to);a.setDuration(650);
      a.addUpdateListener(v->{frac=(Float)v.getAnimatedValue();invalidate();});a.start();
    }
    protected void onDraw(Canvas c){
      float w=getWidth(),h=getHeight(),r=Math.min(w,h)/2-dp(5);
      Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(dp(6));p.setStrokeCap(Paint.Cap.ROUND);
      p.setColor(LINE);c.drawCircle(w/2,h/2,r,p);
      p.setColor(color);
      c.drawArc(w/2-r,h/2-r,w/2+r,h/2+r,-90,360f*frac,false,p);
    }
  }
  View iconChip(String glyph,int color,int sizeDp){
    return iconChipKind(glyphKind(glyph),color,sizeDp);
  }
  View iconChipKind(String kind,int color,int sizeDp){
    FrameLayout chip=new FrameLayout(this);
    boolean social=isSocialKind(kind);
    if(!social)chip.setBackground(round(CHIP_BG,color,14));
    // GitHub mark is black — a light disc behind it keeps it
    // clearly visible on the dark theme as well as the light one.
    else if("github".equals(kind))chip.setBackground(round(0xFFF2F5F9,0xFFD6DEE8,999));
    IconView iv=new IconView(kind,color);
    int pad="github".equals(kind)?dp(2):social?0:Math.max(dp(5),Math.round(dp(sizeDp)*0.18f));
    FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-1,-1);
    lp.setMargins(pad,pad,pad,pad);chip.addView(iv,lp);
    chip.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp),dp(sizeDp)));
    return chip;
  }
  // ScrollView capped at a max height without manually measuring content.
  class CappedScroll extends ScrollView{
    final int maxH;
    CappedScroll(int maxH){super(UiBaseActivity.this);this.maxH=maxH;}
    protected void onMeasure(int w,int h){
      int capped=MeasureSpec.makeMeasureSpec(maxH,MeasureSpec.AT_MOST);
      super.onMeasure(w,capped);
    }
  }
  // Dark rounded bottom sheet with drag handle, dimmed backdrop, slide-up entry.
  // fully guarded — a sheet failure becomes a banner, never an exit.
  Dialog bottomSheet(String title,View content){
    Dialog d=null;
    try{
      d=new Dialog(this);d.requestWindowFeature(Window.FEATURE_NO_TITLE);
      LinearLayout sheet=col();
      GradientDrawable bgd=grad(CARD2,CARD,LINE,28);
      bgd.setCornerRadii(new float[]{dp(28),dp(28),dp(28),dp(28),0,0,0,0});
      sheet.setBackground(bgd);sheet.setPadding(dp(18),dp(10),dp(18),dp(18));sheet.setElevation(dp(8));
      View handle=new View(this);handle.setBackground(round(MUT,0,3));
      LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(dp(44),dp(4));hp.gravity=Gravity.CENTER_HORIZONTAL;
      hp.setMargins(0,dp(2),0,dp(12));sheet.addView(handle,hp);
      if(title!=null&&!title.isEmpty()){
        TextView tt=tv(title,18,TX,true);tt.setPadding(0,0,0,dp(10));sheet.addView(tt);
      }
      int maxH=(int)(getResources().getDisplayMetrics().heightPixels*0.78);
      CappedScroll sv=new CappedScroll(maxH);sv.setFillViewport(false);sv.addView(content);
      sheet.addView(sv,new LinearLayout.LayoutParams(-1,-2));
      d.setContentView(sheet);
      Window w=d.getWindow();
      if(w!=null){w.setLayout(-1,-2);w.setGravity(Gravity.BOTTOM);
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        w.getAttributes().dimAmount=0.62f;}
      sheet.setTranslationY(dp(420));
      final LinearLayout fsheet=sheet;
      d.setOnShowListener(dd->fsheet.animate().translationY(0).setDuration(280)
        .setInterpolator(new android.view.animation.DecelerateInterpolator()).start());
      d.show();return d;
    }catch(Throwable e){
      try{if(d!=null)d.dismiss();}catch(Throwable ignored){}
      showBanner(T("ما قدرنا نفتح هذه النافذة الآن. جرّب مرة ثانية، والتطبيق ما زال مفتوحًا.",
                   "We could not open this window just now. Try again; the app is still open."),1,errDetails(e));
      return new Dialog(this); // unshown dummy: callers may dismiss() safely
    }
  }
  void infoSheet(String title,String msg){
    LinearLayout c=col();c.addView(tv(msg,14,TX,false));
    Button ok=btn(T("حسنًا","OK"),GN,0xFF06281A);
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(16),0,0);
    ok.setLayoutParams(lp);c.addView(ok);
    final Dialog d=bottomSheet(title,c);ok.setOnClickListener(v->d.dismiss());
  }
  void sourcesSheet(){
    infoSheet(T("من أين هذه الأرقام؟","Where do these numbers come from?"),
      T("• استهلاك اليوم: من عدّاد نظام هاتفك منذ منتصف الليل، ونفصل Wi-Fi عن بيانات الجوال، وكل واحد فيه تنزيل ورفع. اضغط رقم اليوم في الرئيسية لترى أكثر التطبيقات استهلاكًا اليوم، وقارنه بزر «استخدام البيانات» في إعدادات النظام. ملاحظة وحدات بسيطة: نعرض GiB (كل 1024 MiB)، وقد يعرض النظام GB أحيانًا فيختلف الرقم قليلًا دون أن يتغير الاستهلاك نفسه.\n\n"
       +"• التخزين والرام: «المقاس» هو ما يراه النظام فعلًا. بجانبه «الاسمي التقريبي» وهو السعة التي يُباع بها الهاتف (مثل 256 GB أو 8 GB) — الفرق محجوز للنظام وأقسامه ونواة النظام والعتاد، وليس مساحة ضائعة منك. التقييم يستعمل المقاس ويعرضه.\n\n"
       +"• من هاتفك مباشرة: الطراز والنظام والبناء، الشاشة، البطارية (نسبة/حرارة/جهد)، المشغل ورموز الشريحة، حالة المزامنة والحماية، وعدد الكاميرات.\n\n"
       +"• محسوب من قياسات حقيقية: درجات التقييم (معادلات على القيم المقروءة، ومدخلات كل درجة بجانبها)، والسعة التقديرية للبطارية من عداد الشحن.\n\n"
       +"• تقدير مُسمّى في مكانه: درجة «القيمة»، ميجابكسل الكاميرا (تقريبي من مصفوفة الحساس)، الاسم التسويقي للشريحة (الرمز الخام بجانبه)، السعة الاسمية، وتصنيف التطبيقات عند غياب تصنيف رسمي («تصنيف تقريبي»).\n\n"
       +"لا نضع أرقامًا من عندنا: ما لا يظهره هاتفك نكتب بجانبه «غير متاح»، وكل قراءة مكتوب وقتها، وزر التحديث يقرأ من جديد.",
        "• Today's usage: from your phone system's counter since midnight, with Wi-Fi and mobile data separated, each with download and upload. Tap today's figure on Home for the top apps today, and compare with the system Data usage page. A simple unit note: we show GiB (steps of 1024 MiB); the system may show GB, so the figure can differ slightly while the usage itself is the same.\n\n"
       +"• Storage and RAM: Measured is what the system actually sees. Beside it, Nominal (approx.) is the size the phone is sold as (like 256 GB or 8 GB) — the difference is reserved for the system, its partitions, kernel and hardware, not space lost from you. The evaluation uses and shows the measured value.\n\n"
       +"• Straight from your phone: model/OS/build, display, battery (charge/temp/voltage), carrier and SIM codes, sync and protection state, camera count.\n\n"
       +"• Computed from real measurements: evaluation scores (formulas over read values, each score shows its inputs) and estimated battery capacity from the charge counter.\n\n"
       +"• Estimates, labelled where they appear: the Value score, camera megapixels (approx. from sensor array), chip marketing name (raw code beside it), nominal capacity, and app categories without an official category (estimated category).\n\n"
       +"No canned numbers: anything your phone does not show is marked Unavailable, every reading is timestamped, and Refresh truly re-reads."));
  }
  View sourceRow(final Runnable refresh){
    LinearLayout r=row();r.setPadding(dp(16),dp(2),dp(16),dp(2));
    r.addView(tv(T("آخر قراءة: ","Last read: ")+nowTime()+" · "+T("من جهازك مباشرة","from your device"),12,MUT,false),
      new LinearLayout.LayoutParams(0,-2,1));
    Button rf=btn(T("تحديث","Refresh"),CARD,CY);rf.setTextSize(12);
    rf.setOnClickListener(v->{lastReadMs=System.currentTimeMillis();refresh.run();
      showBanner(T("أُعيدت القراءة من الجهاز الآن","Re-read from the device just now"),0,null);});
    r.addView(rf);
    Button src=btn(T("من أين هذه البيانات؟","Data sources"),CARD,TX);src.setTextSize(12);
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.setMargins(dp(6),0,0,0);
    src.setLayoutParams(lp);src.setOnClickListener(v->sourcesSheet());r.addView(src);
    return r;
  }

  @Override protected void onCreate(Bundle b){
    super.onCreate(b);
    prefs=getSharedPreferences("waffirha",MODE_PRIVATE);
    ar=!"en".equals(prefs.getString("lang","ar"));
    systemDark=(getResources().getConfiguration().uiMode
      &android.content.res.Configuration.UI_MODE_NIGHT_MASK)
      ==android.content.res.Configuration.UI_MODE_NIGHT_YES;
    darkTheme=RuleLogic.resolveDark(prefs.getString("theme","system"),systemDark);
    fontScaleF=RuleLogic.fontScale(prefs.getString("font","normal"));
    applyPalette();
    applyWindowBars();
    if(!Guard.ok(this)){showTamperScreen();return;}
    Store.rules(this); // migrate legacy block list once
    Store.scheduleNextAlarm(this);
    for(int i=0;i<4;i++)scrollY[i]=Math.max(0,prefs.getInt("scroll_"+i,0));
    getWindow().getDecorView().setLayoutDirection(ar?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
    buildShell();
    showTab(0);
    showSavedCrashIfAny();
    loadAppsAsync();
    if(prefs.getBoolean("protection",false)&&BlockVpnService.hasAnyRule(this))startProtection(false);
    if(getIntent()!=null&&getIntent().getBooleanExtra("start_protection",false))
      ui.postDelayed(()->startProtection(true),500);
  }
  // a modified or damaged copy stops here, calmly, with no detail.
  void showTamperScreen(){
    LinearLayout c=col();c.setBackgroundColor(BG);
    c.setGravity(Gravity.CENTER);c.setPadding(dp(28),dp(28),dp(28),dp(28));
    c.setLayoutDirection(ar?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
    TextView t=tv(T("هذه النسخة معدّلة أو تالفة","This copy is modified or damaged"),
      20,TX,true);
    t.setGravity(Gravity.CENTER);c.addView(t);
    TextView s=tv(T("ثبّت النسخة الأصلية من المطور Dev Mishari.",
                    "Please install the original copy from the developer, Dev Mishari."),
      14,MUT,false);
    s.setGravity(Gravity.CENTER);s.setPadding(0,dp(10),0,0);c.addView(s);
    setContentView(c);
  }
  // returning to the app never rebuilds a tab; live values refresh
  // in place and scroll positions stay exactly where the user left them.
  @Override protected void onResume(){
    super.onResume();
    safeRun(T("العودة للتطبيق","resume"),()->{
      refreshPill();refreshLiveForTab(tab);
      if(tab==1)refreshData();
    });
  }
  @Override protected void onNewIntent(Intent intent){
    super.onNewIntent(intent);setIntent(intent);
    if(intent!=null&&intent.getBooleanExtra("start_protection",false))
      ui.postDelayed(()->startProtection(true),400);
  }
  @Override protected void onPause(){
    super.onPause();
    saveScroll();
  }
  @Override protected void onDestroy(){
    try{ui.removeCallbacksAndMessages(null);}catch(Throwable ignored){}
    try{iconBg.shutdownNow();}catch(Throwable ignored){}
    try{dataBg.shutdownNow();}catch(Throwable ignored){}
    try{bg.shutdownNow();}catch(Throwable ignored){}
    super.onDestroy();
  }
  void saveScroll(){
    try{
      if(currentScroll!=null)scrollY[tab]=Math.max(0,currentScroll.getScrollY());
      SharedPreferences.Editor ed=prefs.edit();
      for(int i=0;i<4;i++)ed.putInt("scroll_"+i,scrollY[i]);
      if(appList!=null){
        ed.putInt("data_list_pos",Math.max(0,appList.getFirstVisiblePosition()));
        View first=appList.getChildAt(0);
        ed.putInt("data_list_top",first==null?0:first.getTop()-appList.getPaddingTop());
      }
      ed.apply();
    }catch(Throwable ignored){}
  }
  void showSavedCrashIfAny(){
    try{
      String report=prefs.getString(MyPhoneApp.KEY_CRASH,"");
      if(report==null||report.isEmpty())return;
      showBanner(T("أُغلق التطبيق في المرة الماضية، وآسفين على الإزعاج. يمكنك نسخ التفاصيل وإرسالها لنا، أو إغلاق هذه الرسالة.",
                   "The app closed last time — sorry for the trouble. You can copy the details and send them to us, or close this message."),1,report);
      bannerDismissAction=()->prefs.edit().remove(MyPhoneApp.KEY_CRASH).apply();
    }catch(Throwable ignored){}
  }


  // Shared overlay state, declared here because the shell, storage and
  // permissions screens all need to close each other's overlays.
  FrameLayout drawerOverlay=null; LinearLayout drawerPanel=null; View drawerDim=null;
  float drawerProgress=0f;
  View permOverlay=null;
  final java.util.Set<String> permExpanded=new java.util.HashSet<>();
  String permQuery="";

  // Implemented by the screen layers below; declared here so lifecycle
  // and theme code can drive the shell without knowing its internals.
  abstract void buildShell();
  abstract void showTab(int t);
  abstract void refreshPill();
  abstract boolean drawerOpen();
  abstract void setDrawerProgress(float prog);
  abstract void closeStorageScreen();
  abstract int[] bgGradient(String id);
  abstract void showDrawer();
  abstract void refreshLiveForTab(int t);
  abstract void appearanceSheet();
  abstract void loadAppsAsync();
  abstract void startProtection(boolean interactive);
  abstract void refreshData();
  abstract void toggleProtection();


  abstract String na();
  abstract View deviceView();
  abstract View homeView();
  abstract void refreshHomeLive();
  abstract View dataView();
  abstract void appSettingsSheet(final Logic.AppItem app);
  abstract void profilesSheet();
  abstract void openPermissionsReport();
  abstract void closePermissionsReport();
  abstract void backupSheet();
  abstract void writeBackup(final Uri uri);
  abstract void readBackup(final Uri uri);
  abstract void openShortcut(final Logic.Shortcut sc);
  abstract View systemView();
  abstract void refreshSystemLive();
  abstract void openStorageScreen();
}
