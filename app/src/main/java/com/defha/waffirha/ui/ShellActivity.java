package com.defha.waffirha.ui;

import android.animation.ValueAnimator;
import android.app.WallpaperManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.util.Config;
import android.view.Gravity;
import android.view.Menu;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.defha.waffirha.MyPhoneApp;
import com.defha.waffirha.R;
import com.defha.waffirha.core.Logic;
import com.defha.waffirha.protection.BlockVpnService;
import com.defha.waffirha.protection.Guard;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Calendar;







/** App shell: top bar, bottom navigation, side drawer and credits. */
public abstract class ShellActivity extends UiBaseActivity {
  void buildShell(){
    root=new FrameLayout(this);root.setBackgroundColor(BG);
    // background layers sit behind everything: image/gradient, then a
    // dim veil for readability, then the shell.
    bgImage=new ImageView(this);bgImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
    root.addView(bgImage,new FrameLayout.LayoutParams(-1,-1));
    bgDimView=new View(this);
    root.addView(bgDimView,new FrameLayout.LayoutParams(-1,-1));
    LinearLayout shell=col();root.addView(shell,new FrameLayout.LayoutParams(-1,-1));
    LinearLayout top=row();top.setPadding(dp(12),dp(10),dp(12),dp(6));
    FrameLayout menu=new FrameLayout(this);menu.setClickable(true);pressScale(menu);
    menu.setBackground(ripple(grad(CARD2,CARD,LINE,16),16));
    menu.setContentDescription(T("القائمة","Menu"));
    IconView menuIcon=new IconView("menu",TX);
    FrameLayout.LayoutParams mip=new FrameLayout.LayoutParams(dp(24),dp(24),Gravity.CENTER);
    menu.addView(menuIcon,mip);
    menu.setLayoutParams(new LinearLayout.LayoutParams(dp(52),dp(48)));
    menu.setOnClickListener(v->showDrawer());
    titleTv=tv("My Phone",21,TX,true);titleTv.setPadding(dp(12),0,dp(12),0);
    protectPill=btn("",CARD,MUT);protectPill.setMinHeight(dp(44));protectPill.setMinimumHeight(dp(44));protectPill.setTextSize(12);protectPill.setOnClickListener(v->toggleProtection());
    top.addView(menu);top.addView(titleTv,new LinearLayout.LayoutParams(0,-2,1));top.addView(protectPill);
    shell.addView(top);
    contentHost=col();shell.addView(contentHost,new LinearLayout.LayoutParams(-1,0,1));
    bottomNav=row();bottomNav.setBackgroundColor(NAV_BG);bottomNav.setPadding(dp(8),dp(6),dp(8),dp(8));
    shell.addView(bottomNav);
    // Floating banner host: overlays content, never pushes it down.
    bannerHost=col();
    FrameLayout.LayoutParams blp=new FrameLayout.LayoutParams(-1,-2,Gravity.TOP);
    blp.setMargins(dp(14),dp(72),dp(14),0);
    root.addView(bannerHost,blp);
    setContentView(root);
    applyBackground(false);
    applyWindowBars();
    buildDrawer();
    refreshPill();
  }
  void refreshPill(){
    if(protectPill==null)return;
    boolean on=BlockVpnService.running;
    protectPill.setText(on?T("الحماية تعمل","Protection on"):T("الحماية متوقفة","Protection off"));
    protectPill.setTextColor(on?GN:MUT);
    protectPill.setBackground(ripple(round(on?BADGE_ALLOW_BG:CARD,on?GN:LINE,20),20));
  }
  String[] tabNames(){return new String[]{T("الرئيسية","Home"),T("البيانات","Data"),T("النظام","System"),T("الجهاز","Device")};}
  String[] tabIcons(){return new String[]{"home","data","gear","device"};}
  // guarded — a section that fails to build shows an error card
  // with copyable details instead of taking the whole app down.
  void showTab(int t){
    try{showTabInner(t);}
    catch(Throwable e){
      tabCache[t]=null;
      MyPhoneApp.currentSection=Logic.sectionName(t,deviceSection,null);
      try{
        contentHost.removeAllViews();
        LinearLayout page=col();page.setPadding(0,dp(6),0,dp(20));
        page.addView(errorCard(tabNames()[Math.max(0,Math.min(3,t))],e));
        Button home=btn(T("العودة للرئيسية","Back to Home"),GN,0xFF06281A);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.setMargins(dp(14),dp(6),dp(14),dp(6));home.setLayoutParams(lp);
        home.setOnClickListener(v->{if(t!=0)showTab(0);});
        page.addView(home);
        contentHost.addView(scroll(page));
      }catch(Throwable ignored){}
      showBanner(T("هذا القسم ما ظهر الآن، وباقي التطبيق يعمل. جرّب قسمًا آخر، أو انسخ التفاصيل وأرسلها لنا.",
                   "This section did not appear just now; the rest of the app works. Try another section, or copy the details and send them to us."),1,errDetails(e));
    }
  }
  View errorCard(String title,Throwable e){
    LinearLayout c=card();
    c.setBackground(grad(BADGE_BLOCK_BG,CARD,RD,22));
    c.addView(tv(title,16,AM,true));
    c.addView(tv(T("هذا الجزء ما ظهر الآن، وباقي التطبيق يعمل بشكل طبيعي. يمكنك الرجوع، أو نسخ التفاصيل وإرسالها لنا.",
                   "This part did not appear just now; the rest of the app works normally. You can go back, or copy the details and send them to us."),13,TX,false));
    Button cp=btn(T("نسخ التفاصيل","Copy details"),CARD,CY);
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(10),0,0);
    cp.setLayoutParams(lp);
    final String det=errDetails(e);
    cp.setOnClickListener(v->{
      ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
      cm.setPrimaryClip(ClipData.newPlainText("details",det));
      Toast.makeText(this,T("نُسخت التفاصيل","Details copied"),Toast.LENGTH_SHORT).show();});
    c.addView(cp);
    return c;
  }
  // Rebuild one tab (section change / refresh / evaluation) while keeping
  // its saved scroll position; other tabs keep their cached views.
  void showTabFresh(int t){
    saveScroll();
    tabCache[t]=null;
    showTab(t);
  }
  void goDevice(int section){
    if(section!=deviceSection){deviceSection=section;scrollY[3]=0;tabCache[3]=null;}
    showTab(3);
  }
  void showTabInner(int t){
    saveScroll();
    tab=t;lastReadMs=System.currentTimeMillis();
    MyPhoneApp.currentSection=Logic.sectionName(t,deviceSection,null);
    contentHost.removeAllViews();bottomNav.removeAllViews();
    String[] names=tabNames();
    titleTv.setText(t==0?"My Phone":names[t]);
    for(int i=0;i<4;i++){
      final int idx=i;
      LinearLayout item=col();item.setGravity(Gravity.CENTER_HORIZONTAL);
      View ind=new View(this);ind.setBackground(round(CY,0,3));
      LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(36),dp(3));
      ip.gravity=Gravity.CENTER_HORIZONTAL;ip.setMargins(0,0,0,dp(3));
      ind.setLayoutParams(ip);ind.setAlpha(i==t?1f:0f);
      if(i==t){ind.setScaleX(0.3f);ind.animate().scaleX(1f).setDuration(260).start();}
      item.addView(ind);
      LinearLayout b=col();b.setGravity(Gravity.CENTER_HORIZONTAL);b.setClickable(true);
      b.setPadding(0,dp(5),0,dp(5));
      b.setBackground(ripple(i==t?grad(CARD2,CARD,LINE,16):round(Color.TRANSPARENT,0,16),16));
      IconView iv=new IconView(tabIcons()[i],i==t?CY:MUT);
      b.addView(iv,new LinearLayout.LayoutParams(dp(24),dp(24)));
      TextView lab=tv(names[i],12,i==t?CY:MUT,i==t);lab.setGravity(Gravity.CENTER);
      b.addView(lab);
      b.setContentDescription(names[i]);
      b.setOnClickListener(v->{if(idx!=tab)showTab(idx);});
      item.addView(b,new LinearLayout.LayoutParams(-1,-2));
      bottomNav.addView(item,new LinearLayout.LayoutParams(0,-2,1));
    }
    if(tabCache[t]==null){
      if(t==0)tabCache[t]=homeView();
      else if(t==1)tabCache[t]=dataView();
      else if(t==2)tabCache[t]=systemView();
      else tabCache[t]=deviceView();
    }
    View v=tabCache[t];
    if(v.getParent() instanceof ViewGroup)((ViewGroup)v.getParent()).removeView(v);
    contentHost.addView(v,new LinearLayout.LayoutParams(-1,-1));
    currentScroll=tabScrolls[t];
    if(currentScroll!=null){
      final ScrollView sv=currentScroll;final int y=Logic.clampScroll(scrollY[t],Integer.MAX_VALUE);
      sv.post(()->sv.scrollTo(0,y));
    }
    refreshPill();
    refreshLiveForTab(t);
  }
  // Refresh only the live values of a cached tab, in place.
  void refreshLiveForTab(int t){
    try{
      if(t==0)refreshHomeLive();
      else if(t==2)refreshSystemLive();
    }catch(Throwable ignored){}
  }
  ScrollView scroll(View v){ScrollView s=new ScrollView(this);s.setFillViewport(true);s.setClipToPadding(false);s.setPadding(0,0,0,dp(10));s.addView(v);return s;}

  // ---------- Drawer ----------
  // ---------- v1.7 background: gradients, own photo, phone wallpaper --
  int[] bgGradient(String id){
    switch(Logic.validBgChoice(id)){
      case "midnight":return new int[]{0xFF0B1026,0xFF1B2A52,0xFF07111F};
      case "ocean":return new int[]{0xFF04263B,0xFF0A4D68,0xFF06283D};
      case "violet":return new int[]{0xFF1D1033,0xFF3B1D5E,0xFF120A24};
      case "forest":return new int[]{0xFF0A2418,0xFF14532D,0xFF071A10};
      case "sunset":return new int[]{0xFF2B1030,0xFF7C2D4E,0xFFB45309};
      case "sand":return new int[]{0xFFF7EBD9,0xFFEFD9B4,0xFFF3E5CF};
      case "sky":return new int[]{0xFFDCEEFF,0xFFB9DCFF,0xFFEAF6FF};
      case "rose":return new int[]{0xFFFDE7EF,0xFFFBCFE0,0xFFFFF1F6};
      default:return null;
    }
  }
  String bgName(String id){
    switch(Logic.validBgChoice(id)){
      case "midnight":return T("ليل عميق","Deep night");
      case "ocean":return T("محيط","Ocean");
      case "violet":return T("بنفسجي","Violet");
      case "forest":return T("غابة","Forest");
      case "sunset":return T("غروب","Sunset");
      case "sand":return T("رمل فاتح","Light sand");
      case "sky":return T("سماء فاتحة","Light sky");
      case "rose":return T("وردي فاتح","Light rose");
      case "photo":return T("صورتي","My photo");
      default:return T("الافتراضية","Default");
    }
  }
  File bgPhotoFile(){return new File(getFilesDir(),"bg_photo.jpg");}
  void applyBackground(boolean rebuild){
    if(rebuild){rebuildUiInstant();return;}
    if(bgImage==null||root==null)return;
    safeRun(T("الخلفية","background"),()->{
      String choice=bgChoice();
      int dim=Logic.clampPercent(prefs.getInt("bg_dim",45));
      if(choice.equals("default")){
        bgImage.setImageDrawable(null);bgDimView.setBackgroundColor(Color.TRANSPARENT);
        root.setBackgroundColor(BG);
      }else if(choice.equals("photo")){
        root.setBackgroundColor(BG);
        loadBgPhotoAsync();
        int veil=darkTheme?0x000000:0xFFFFFF;
        bgDimView.setBackgroundColor(((dim*255/100)<<24)|veil);
      }else{
        int[] cols=bgGradient(choice);
        GradientDrawable g=new GradientDrawable(
          GradientDrawable.Orientation.TL_BR,cols);
        bgImage.setImageDrawable(g);
        bgDimView.setBackgroundColor(Color.TRANSPARENT);
        root.setBackgroundColor(cols[0]);
      }
      applyWindowBars();
    });
  }
  void loadBgPhotoAsync(){
    bgLoadToken=bgLoadToken+1; final int token=bgLoadToken;
    final int blur=Logic.clampPercent(prefs.getInt("bg_blur",35));
    bg.execute(()->{
      Bitmap bmp=null;
      try{
        File f=bgPhotoFile();
        if(f.exists()){
          BitmapFactory.Options o=new BitmapFactory.Options();
          o.inSampleSize=2;
          bmp=BitmapFactory.decodeFile(f.getAbsolutePath(),o);
          if(bmp!=null&&blur>0){
            // Cheap honest blur: shrink hard, let CENTER_CROP upscale it.
            int w=Math.max(24,bmp.getWidth()*(110-blur)/110/4);
            int h=Math.max(24,bmp.getHeight()*(110-blur)/110/4);
            Bitmap small=Bitmap.createScaledBitmap(bmp,w,h,true);
            if(small!=bmp)bmp.recycle();
            bmp=small;
          }
        }
      }catch(Throwable ignored){}
      final Bitmap fb=bmp;
      ui.post(()->{
        if(token!=bgLoadToken||bgImage==null)return;
        if(fb!=null){bgPhotoBmp=fb;bgImage.setImageBitmap(fb);}
        else{
          bgImage.setImageDrawable(null);
          showBanner(T("صورة الخلفية غير موجودة الآن. اختر صورة من المظهر والخلفية.",
                       "The background photo is not here now. Pick one from Appearance & background."),3,null);
        }
      });
    });
  }
  void setBgChoice(String id){
    prefs.edit().putString("bg_choice",Logic.validBgChoice(id)).apply();
    applyBackground(true);
  }
  void pickBgPhoto(){
    try{
      Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
      i.addCategory(Intent.CATEGORY_OPENABLE);
      i.setType("image/*");
      startActivityForResult(i,61);
    }catch(Exception e){
      toast(T("ما قدرنا نفتح منتقي الصور الآن.","We could not open the photo picker just now."));
    }
  }
  void saveBgPhotoFrom(Uri uri){
    bg.execute(()->{
      boolean ok=false;
      try{
        InputStream in=getContentResolver().openInputStream(uri);
        BitmapFactory.Options bounds=new BitmapFactory.Options();
        bounds.inJustDecodeBounds=true;
        BitmapFactory.decodeStream(in,null,bounds);in.close();
        int sample=1;
        while(bounds.outWidth/sample>1440||bounds.outHeight/sample>2560)sample*=2;
        BitmapFactory.Options o=new BitmapFactory.Options();o.inSampleSize=sample;
        in=getContentResolver().openInputStream(uri);
        Bitmap bmp=BitmapFactory.decodeStream(in,null,o);in.close();
        if(bmp!=null){
          FileOutputStream out=new FileOutputStream(bgPhotoFile());
          bmp.compress(Bitmap.CompressFormat.JPEG,88,out);
          out.flush();out.close();ok=true;
        }
      }catch(Throwable ignored){}
      final boolean fok=ok;
      ui.post(()->{
        if(fok){setBgChoice("photo");
          showBanner(T("أصبحت صورتك خلفية التطبيق. عدّل التعتيم والضبابية من المظهر والخلفية.",
                       "Your photo is now the app background. Tune dim and blur in Appearance & background."),0,null);}
        else showBanner(T("ما قدرنا نقرأ هذه الصورة. جرّب صورة أخرى.",
                          "We could not read that photo. Try another one."),1,null);
      });
    });
  }
  void usePhoneWallpaper(){
    bg.execute(()->{
      boolean ok=false;
      try{
        WallpaperManager wm=WallpaperManager.getInstance(this);
        Drawable d=wm.getDrawable();
        if(d!=null){
          int w=Math.min(1080,Math.max(360,d.getIntrinsicWidth()));
          int h=Math.min(1920,Math.max(640,d.getIntrinsicHeight()));
          Bitmap bmp=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
          Canvas c=new Canvas(bmp);d.setBounds(0,0,w,h);d.draw(c);
          FileOutputStream out=new FileOutputStream(bgPhotoFile());
          bmp.compress(Bitmap.CompressFormat.JPEG,88,out);
          out.flush();out.close();ok=true;
        }
      }catch(Throwable ignored){}
      final boolean fok=ok;
      ui.post(()->{
        if(fok){setBgChoice("photo");
          showBanner(T("أخذنا خلفية هاتفك الحالية خلفيةً للتطبيق.",
                       "Your current phone wallpaper is now the app background."),0,null);}
        else showBanner(T("هاتفك لم يسمح بقراءة خلفيته الحالية من هنا، ولا مشكلة — اختر الصورة نفسها من معرضك بزر «صورة من معرضي».",
                          "Your phone did not let us read its current wallpaper here — no problem, pick the same image from your gallery with My photo."),3,null);
      });
    });
  }

  // drawer: our own overlay panel anchored to the START edge (the
  // same side as the menu button: right in Arabic RTL, left in English).
  // It follows the finger while dragging — from the edge strip to open,
  // from the panel or the dim area to close — with the dim proportional
  // to progress, and snaps smoothly on release. The old dialog opened
  // from the opposite side with a reversed slide, which felt wrong.
  class DrawerPanel extends LinearLayout{
    final float[] st=new float[5];float downX,downY;boolean dragging=false;
    DrawerPanel(){super(ShellActivity.this);setOrientation(VERTICAL);}
    public boolean onInterceptTouchEvent(MotionEvent ev){
      switch(ev.getActionMasked()){
        case MotionEvent.ACTION_DOWN:
          downX=ev.getRawX();downY=ev.getRawY();dragging=false;
          st[0]=ev.getRawX();st[1]=drawerProgress;st[2]=ev.getRawX();
          st[3]=ev.getEventTime();st[4]=0;return false;
        case MotionEvent.ACTION_MOVE:
          if(!dragging&&Math.abs(ev.getRawX()-downX)>dp(10)
              &&Math.abs(ev.getRawX()-downX)>Math.abs(ev.getRawY()-downY)*1.4f)
            dragging=true;
          return dragging;
        default:return dragging;
      }
    }
    public boolean onTouchEvent(MotionEvent ev){
      if(dragging){drawerDrag(this,ev,st);
        if(ev.getActionMasked()==MotionEvent.ACTION_UP
            ||ev.getActionMasked()==MotionEvent.ACTION_CANCEL)dragging=false;
        return true;}
      return super.onTouchEvent(ev);
    }
  }
  int drawerWidthPx(){return (int)(getResources().getDisplayMetrics().widthPixels*0.86);}
  float drawerClosedX(){return ar?drawerWidthPx():-drawerWidthPx();}
  void setDrawerProgress(float prog){
    drawerProgress=Math.max(0,Math.min(1,prog));
    if(drawerPanel!=null)drawerPanel.setTranslationX(drawerClosedX()*(1-drawerProgress));
    if(drawerDim!=null)drawerDim.setAlpha(0.62f*drawerProgress);
    if(drawerOverlay!=null)
      drawerOverlay.setVisibility(drawerProgress<=0.001f?View.GONE:View.VISIBLE);
  }
  void animateDrawer(boolean open){
    if(drawerOverlay==null)buildDrawer();
    drawerOverlay.setVisibility(View.VISIBLE);
    final float from=drawerProgress,to=open?1f:0f;
    ValueAnimator a=ValueAnimator.ofFloat(from,to);
    a.setDuration(280);
    a.setInterpolator(new android.view.animation.DecelerateInterpolator());
    a.addUpdateListener(v->setDrawerProgress((Float)v.getAnimatedValue()));
    a.start();
  }
  void closeDrawer(){if(drawerProgress>0)animateDrawer(false);}
  boolean drawerOpen(){return drawerProgress>0.5f;}
  // Finger-following drag: delta in the opening direction increases
  // progress. In RTL the panel lives on the right, so dragging left
  // (negative dx) opens; in LTR dragging right opens. Never reversed.
  void drawerDrag(View v,MotionEvent ev,float[] state){
    // state: [downX, startProgress, lastX, lastTime, velocity]
    switch(ev.getActionMasked()){
      case MotionEvent.ACTION_DOWN:
        state[0]=ev.getRawX();state[1]=drawerProgress;
        state[2]=ev.getRawX();state[3]=ev.getEventTime();state[4]=0;
        if(drawerOverlay!=null)drawerOverlay.setVisibility(View.VISIBLE);
        break;
      case MotionEvent.ACTION_MOVE:{
        float dx=ev.getRawX()-state[0];
        float openDx=ar?-dx:dx;
        setDrawerProgress(state[1]+openDx/Math.max(1,drawerWidthPx()));
        long dt=Math.max(1,ev.getEventTime()-(long)state[3]);
        state[4]=(ev.getRawX()-state[2])/dt*1000f;
        state[2]=ev.getRawX();state[3]=ev.getEventTime();
        break;}
      case MotionEvent.ACTION_UP:
      case MotionEvent.ACTION_CANCEL:{
        float vel=ar?-state[4]:state[4]; // px/s in opening direction
        boolean open=vel>650||(vel>-650&&drawerProgress>0.45f);
        // A plain tap on the dim area closes; a tap on the edge strip opens.
        if(Math.abs(ev.getRawX()-state[0])<dp(8))
          open=v==drawerDim?false:true;
        animateDrawer(open);
        break;}
    }
  }
  void buildDrawer(){
    drawerOverlay=new FrameLayout(this);
    drawerDim=new View(this);drawerDim.setBackgroundColor(0xFF000000);
    drawerDim.setAlpha(0f);
    drawerOverlay.addView(drawerDim,new FrameLayout.LayoutParams(-1,-1));
    final float[] dimState=new float[5];
    drawerDim.setOnTouchListener((v,ev)->{drawerDrag(v,ev,dimState);return true;});
    drawerPanel=new DrawerPanel();
    drawerPanel.setBackground(grad(DRAWER1,NAV_BG,LINE,0));
    drawerPanel.setPadding(dp(18),dp(20),dp(18),dp(18));
    drawerPanel.setElevation(dp(12));
    FrameLayout.LayoutParams plp=new FrameLayout.LayoutParams(drawerWidthPx(),-1,
      ar?Gravity.RIGHT:Gravity.LEFT);
    drawerOverlay.addView(drawerPanel,plp);
    ScrollView sv=new ScrollView(this);
    LinearLayout p=col();sv.addView(p);
    drawerPanel.addView(sv,new LinearLayout.LayoutParams(-1,-1));
    fillDrawerContent(p);
    root.addView(drawerOverlay,new FrameLayout.LayoutParams(-1,-1));
    // Edge strip on the START side: swipe inward to open, finger-followed.
    View edge=new View(this);
    FrameLayout.LayoutParams elp=new FrameLayout.LayoutParams(dp(12),-1,
      ar?Gravity.RIGHT:Gravity.LEFT);
    root.addView(edge,elp);
    final float[] edgeState=new float[5];
    edge.setOnTouchListener((v,ev)->{
      if(drawerProgress>0.01f)return false;
      drawerDrag(v,ev,edgeState);return true;});
    // Keep the banner above the drawer.
    if(bannerHost!=null){root.removeView(bannerHost);
      FrameLayout.LayoutParams blp=new FrameLayout.LayoutParams(-1,-2,Gravity.TOP);
      blp.setMargins(dp(14),dp(72),dp(14),0);root.addView(bannerHost,blp);}
    setDrawerProgress(0f);
  }
  void showDrawer(){
    safeRun(T("القائمة","menu"),()->{
      if(drawerOverlay==null)buildDrawer();
      animateDrawer(true);
    });
  }
  void fillDrawerContent(LinearLayout p){
    LinearLayout head=row();
    ImageView logo=new ImageView(this);
    logo.setImageResource(R.drawable.ic_app_logo);
    logo.setContentDescription("My Phone");
    head.addView(logo,new LinearLayout.LayoutParams(dp(54),dp(54)));
    LinearLayout headTx=col();headTx.setPadding(dp(12),0,dp(12),0);
    headTx.addView(tv("My Phone",24,TX,true));
    headTx.addView(tv(T("هاتفي — بياناتك وجهازك تحت يدك","Your data and device, in your hands"),13,MUT,false));
    head.addView(headTx,new LinearLayout.LayoutParams(0,-2,1));
    p.addView(head);
    TextView ver=tv(T("الإصدار v2.4","Version v2.4"),12,GN,true);ver.setPadding(0,dp(6),0,dp(12));p.addView(ver);
    String[][] items={
      {T("الرئيسية","Home"),"0","home"},{T("توفير البيانات","Data Saver"),"1","data"},
      {T("النظام","System"),"2","gear"},
      {T("معلومات السوفت وير","Software Info"),"30","info"},
      {T("معلومات الهارد وير","Hardware Info"),"31","device"},
      {T("تقييم الهاتف","Phone Evaluation"),"32","star"}};
    for(String[] it:items){
      LinearLayout b=row();b.setClickable(true);pressScale(b);
      b.setBackground(ripple(grad(CARD2,CARD,LINE,16),16));
      b.setPadding(dp(10),dp(8),dp(10),dp(8));
      b.addView(iconChipKind(it[2],CY,38));
      b.addView(tv("  "+it[0],14,TX,true),new LinearLayout.LayoutParams(0,-2,1));
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(4),0,dp(4));b.setLayoutParams(lp);
      b.setOnClickListener(v->{closeDrawer();int c=Integer.parseInt(it[1]);
        if(c>=30)goDevice(c-30);else showTab(c);});
      p.addView(b);
    }
    String[][] extra={
      {T("الملفات والجدولة — دراسة/عمل/نوم","Profiles & schedule — study/work/sleep"),"profiles","clock"},
      {T("تقرير الصلاحيات","Permissions report"),"perms","shield"},
      {T("النسخ الاحتياطي والاستعادة","Backup & restore"),"backup","backup"},
      {T("المظهر والخلفية وحجم الخط","Appearance, background & font"),"look","palette"}};
    for(String[] it:extra){
      LinearLayout b=row();b.setClickable(true);pressScale(b);
      b.setBackground(ripple(grad(CARD2,CARD,LINE,16),16));
      b.setPadding(dp(10),dp(8),dp(10),dp(8));
      b.addView(iconChipKind(it[2],CY,38));
      TextView bl=tv("  "+it[0],14,TX,true);
      b.addView(bl,new LinearLayout.LayoutParams(0,-2,1));
      LinearLayout.LayoutParams lp3=new LinearLayout.LayoutParams(-1,-2);
      lp3.setMargins(0,dp(4),0,dp(4));b.setLayoutParams(lp3);
      final String act=it[1];
      b.setOnClickListener(v->{closeDrawer();
        if(act.equals("profiles"))profilesSheet();
        else if(act.equals("perms"))openPermissionsReport();
        else if(act.equals("backup"))backupSheet();
        else appearanceSheet();});
      p.addView(b);
    }
    Button lang=btn(T("لغة التطبيق: العربية — English","App language: English — العربية"),CARD,CY);
    lang.setOnClickListener(v->{prefs.edit().putString("lang",ar?"en":"ar").apply();
      ar=!ar;
      getWindow().getDecorView().setLayoutDirection(
        ar?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
      rebuildUiInstant();});
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(10),0,dp(4));lang.setLayoutParams(lp);p.addView(lang);
    Button priv=btn(T("الخصوصية والشروط","Privacy & Terms"),CARD,TX);
    priv.setOnClickListener(v->{closeDrawer();showPrivacy();});p.addView(priv);
    Button about=btn(T("حول التطبيق","About"),CARD,TX);
    about.setOnClickListener(v->{closeDrawer();showAbout();});p.addView(about);
    Button un=btn(T("إلغاء تثبيت التطبيق","Uninstall app"),BADGE_BLOCK_BG,RD);
    LinearLayout.LayoutParams lp2=new LinearLayout.LayoutParams(-1,-2);lp2.setMargins(0,dp(12),0,dp(4));un.setLayoutParams(lp2);
    un.setOnClickListener(v->{closeDrawer();
      try{startActivity(new Intent(Intent.ACTION_DELETE,Uri.parse("package:"+getPackageName())));}catch(Exception e){toast(T("ما قدرنا نفتح صفحة إلغاء التثبيت الآن. يمكنك حذف التطبيق من إعدادات الهاتف.","We could not open the uninstall page just now. You can remove the app from your phone settings."));}});
    p.addView(un);
    p.addView(developerCredits());
  }
  // Developer credits & contact (Dev Mishari). v2.1 order: WhatsApp card
  // (name only, no number) above Telegram, then Instagram — Telegram and
  // Instagram show their username large and clear — then a YouTube /
  // Telegram channel / GitHub icon row. Links are decrypted by the
  // native guard at tap time; no URL or number sits in the dex.
  void openLink(int idx,String label){
    String uri=Guard.link(this,idx);
    if(uri==null||uri.isEmpty()){
      showBanner(T("ما قدرنا نفتح "+label+" الآن.",
                   "We could not open "+label+" just now."),3,null);
      return;
    }
    try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(uri)));}
    catch(Exception e){
      showBanner(T("ما لقينا تطبيقًا يفتح "+label+" على هاتفك الآن.",
                   "No app on your phone could open "+label+" just now."),3,null);
    }
  }
  View contactUserCard(String kind,int color,String label,String username,int idx){
    LinearLayout r=row();r.setClickable(true);pressScale(r);
    r.setBackground(ripple(grad(CARD2,CARD,LINE,16),16));
    r.setPadding(dp(12),dp(10),dp(12),dp(10));
    r.addView(iconChipKind(kind,color,42));
    LinearLayout mid=col();mid.setPadding(dp(12),0,dp(6),0);
    mid.addView(tv(label,13,MUT,true));
    TextView v=tv(username,17,TX,true);v.setTextDirection(View.TEXT_DIRECTION_LTR);
    v.setSingleLine(true);
    mid.addView(v);
    r.addView(mid,new LinearLayout.LayoutParams(0,-2,1));
    r.addView(tv(T("فتح ‹","Open ›"),12,CY,true));
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
    lp.setMargins(0,dp(3),0,dp(3));r.setLayoutParams(lp);
    r.setOnClickListener(x->openLink(idx,label));
    return r;
  }
  // Full-width contact card showing the name only (WhatsApp: no number).
  View contactNameCard(String kind,int color,String label,int idx){
    LinearLayout r=row();r.setClickable(true);pressScale(r);
    r.setBackground(ripple(grad(CARD2,CARD,LINE,16),16));
    r.setPadding(dp(12),dp(10),dp(12),dp(10));
    r.addView(iconChipKind(kind,color,42));
    LinearLayout mid=col();mid.setPadding(dp(12),0,dp(6),0);
    mid.addView(tv(label,17,TX,true));
    r.addView(mid,new LinearLayout.LayoutParams(0,-2,1));
    r.addView(tv(T("فتح ‹","Open ›"),12,CY,true));
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
    lp.setMargins(0,dp(3),0,dp(3));r.setLayoutParams(lp);
    r.setOnClickListener(x->openLink(idx,label));
    return r;
  }
  View contactIconTile(String kind,int color,String label,int idx){
    LinearLayout t=col();t.setClickable(true);pressScale(t);
    t.setBackground(ripple(grad(CARD2,CARD,LINE,16),16));
    t.setPadding(dp(6),dp(10),dp(6),dp(10));
    t.setGravity(Gravity.CENTER_HORIZONTAL);
    View chip=iconChipKind(kind,color,40);
    LinearLayout.LayoutParams cl=new LinearLayout.LayoutParams(dp(40),dp(40));
    cl.gravity=Gravity.CENTER_HORIZONTAL;t.addView(chip,cl);
    TextView n=tv(label,12.5f,TX,true);n.setGravity(Gravity.CENTER);
    n.setPadding(0,dp(6),0,0);n.setSingleLine(true);
    t.addView(n);
    t.setOnClickListener(x->openLink(idx,label));
    return t;
  }
  LinearLayout developerCredits(){
    LinearLayout c=col();c.setPadding(0,dp(16),0,dp(6));
    c.addView(tv(T("معلوماتي","My info"),14,CY,true));
    c.addView(contactNameCard("whatsapp",GN,T("واتساب","WhatsApp"),0));
    c.addView(contactUserCard("telegram",CY,T("تيليغرام","Telegram"),
      "@TheLoneSpider",1));
    c.addView(contactUserCard("instagram",AM,T("إنستغرام","Instagram"),
      "@dev_mishari",3));
    LinearLayout tiles=row();
    String[][] spec={
      {"youtube",T("يوتيوب","YouTube"),"4"},
      {"channel",T("قناة تيليغرام","Telegram channel"),"2"},
      {"github","GitHub","5"}};
    int[] colors={RD,PU,TX};
    for(int i=0;i<spec.length;i++){
      View t=contactIconTile(spec[i][0],colors[i],spec[i][1],
        Integer.parseInt(spec[i][2]));
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
      lp.setMargins(i==0?0:dp(4),dp(3),i==spec.length-1?0:dp(4),dp(3));
      t.setLayoutParams(lp);tiles.addView(t);
    }
    c.addView(tiles);
    int year=Calendar.getInstance().get(Calendar.YEAR);
    TextView copy=tv("© "+year+" Dev Mishari",12,MUT,true);
    copy.setGravity(Gravity.CENTER);copy.setPadding(0,dp(10),0,0);
    c.addView(copy);
    return c;
  }
  void showPrivacy(){
    infoSheet(T("الخصوصية والشروط","Privacy & Terms"),
      T("الحظر يعمل داخل هاتفك فقط، ولا يرسل بياناتك إلى أي مكان. وضع «مسموح عند الفتح» يحتاج وصول الاستخدام ليعرف التطبيق المفتوح الآن، وبدونه تبقى تلك التطبيقات محظورة حتى تفعّله. التطبيقات التي لم تحظرها لا تمر بالتطبيق. أرقام الاستهلاك والتخزين نقرأها من هاتفك ونعرضها لك هنا فقط. وقسم «النظام» يفتح صفحات إعدادات هاتفك عندما تضغطها، ولا يغيّر شيئًا دون علمك.",
        "Blocking works inside your phone only and sends your data nowhere. Allow-only-while-open needs Usage access to know which app is open now; without it those apps stay blocked until you enable it. Apps you have not blocked never pass through the app. Usage and storage numbers are read from your phone and shown only here. The System section opens your phone settings pages when you tap them and changes nothing without you."));
  }
  void showAbout(){
    LinearLayout c=col();
    ImageView logo=new ImageView(this);
    logo.setImageResource(R.drawable.ic_app_logo);
    logo.setContentDescription("My Phone");
    LinearLayout.LayoutParams llp=new LinearLayout.LayoutParams(dp(84),dp(84));
    llp.gravity=Gravity.CENTER_HORIZONTAL;llp.setMargins(0,0,0,dp(10));
    logo.setLayoutParams(llp);c.addView(logo);
    c.addView(tv(T("هاتفي يساعدك على إعدادات إنترنت لكل تطبيق (حظر دائم، سماح عند الفتح، جدولة وملفات وحدود بيانات)، والوصول السريع لإعدادات هاتفك، ومعرفة معلومات جهازك وتخزينه. الأرقام من هاتفك، وأي رقم تقديري نكتب بجانبه أنه تقدير.",
        "My Phone helps you set per-app internet rules (always blocked, allowed only while open, schedules, profiles and data limits), reach your phone settings quickly, and see your device and storage information. Numbers come from your phone, and any estimate is labelled as one."),14,TX,false));
    c.addView(developerCredits());
    TextView legal=tv(T("إشعارات قانونية — مصادر الأيقونات ورخصها","Legal notices — icon sources & licences"),12,MUT,true);
    legal.setGravity(Gravity.CENTER);legal.setPadding(0,dp(14),0,dp(2));
    legal.setClickable(true);
    legal.setOnClickListener(v->infoSheet(
      T("إشعارات قانونية","Legal notices"),
      T("أيقونات الواجهة من Material Symbols من Google، برخصة Apache-2.0. أيقونات واتساب وتيليغرام وإنستغرام ويوتيوب وGitHub الدائرية أرسلها المطور نفسه، والعلامات والأسماء ملك لأصحابها ولا ندّعي ملكيتها أو أي ارتباط بهم. الأيقونات مضمّنة داخل التطبيق وتعمل دون إنترنت.",
        "Interface icons are Material Symbols by Google under Apache-2.0. The circular WhatsApp, Telegram, Instagram, YouTube and GitHub icons were supplied by the developer; the brands and names belong to their owners and we claim no ownership or affiliation. Icons are bundled in the app and work offline.")));
    c.addView(legal);
    bottomSheet("My Phone v2.4",c);
  }
  // ---------- Device readings (shared) ----------
}
