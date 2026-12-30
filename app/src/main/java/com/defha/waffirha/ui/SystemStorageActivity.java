package com.defha.waffirha.ui;

import android.app.usage.ExternalStorageStats;
import android.app.usage.StorageStats;
import android.app.usage.StorageStatsManager;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Process;
import android.os.StatFs;
import android.os.UserHandle;
import android.os.storage.StorageManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import com.defha.waffirha.R;
import com.defha.waffirha.core.Logic;
import com.defha.waffirha.data.Store;
import com.defha.waffirha.protection.BlockVpnService;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;







/** System shortcuts catalog and the in-app storage screen. */
public abstract class SystemStorageActivity extends HomeDataActivity {
  boolean tryOpenSettings(String[] actions,StringBuilder details){
    for(String a:actions){
      try{
        Intent i=new Intent(a);
        if(getPackageManager().resolveActivity(i,0)==null){details.append(a).append(": no activity\n");continue;}
        startActivity(i);details.append(a).append(": opened\n");return true;
      }catch(Exception e){details.append(a).append(": ").append(e.getMessage()).append("\n");}
    }
    return false;
  }
  long clearCache(File f){
    if(f==null||!f.exists())return 0;long n=0;
    File[] kids=f.listFiles();if(kids!=null)for(File k:kids)n+=clearCache(k);
    long len=f.isFile()?f.length():0;if(f.delete())n+=len;return n;
  }
  // One shortcut card, built in isolation so one failure never kills the tab.
  void addSystemCard(LinearLayout page,String name,java.util.function.Supplier<View> build){
    page.addView(Logic.isolate(build,e->errorCard(name,e)));
  }
  View shortcutCard(final Logic.Shortcut sc){
    final String title=sc.title(ar);
    LinearLayout c=card();c.setClickable(true);pressScale(c);
    c.setBackground(ripple(grad(CARD2,CARD,LINE,22),22));
    LinearLayout r=row();
    r.addView(iconChipKind(Logic.iconKindForShortcut(sc.id),sc.color,48));
    LinearLayout mid=col();mid.setPadding(dp(12),0,dp(8),0);
    mid.addView(tv(title,16,TX,true));
    mid.addView(tv(sc.desc(ar),12,MUT,false));
    r.addView(mid,new LinearLayout.LayoutParams(0,-2,1));
    final FrameLayout star=new FrameLayout(this);
    final IconView starIcon=new IconView("star",sysFavs().contains(sc.id)?AM:MUT);
    starIcon.filled=sysFavs().contains(sc.id);
    star.addView(starIcon,new FrameLayout.LayoutParams(dp(26),dp(26),Gravity.CENTER));
    star.setLayoutParams(new LinearLayout.LayoutParams(dp(42),dp(44)));
    star.setClickable(true);pressScale(star);
    star.setContentDescription(T("تثبيت في المفضلة","Pin to favourites"));
    star.setOnClickListener(v->safeRun(T("المفضلة","favourites"),()->{
      Set<String> favs=Logic.toggleFavourite(sysFavs(),sc.id);
      prefs.edit().putStringSet("sys_favs",favs).apply();
      boolean on=favs.contains(sc.id);
      starIcon.setIcon("star",on?AM:MUT,on);
      haptic();
      if(sysGroup.equals("fav"))renderSystemList(true);
    }));
    r.addView(star);
    TextView open=tv(T("فتح ‹","Open ›"),13,CY,true);
    open.setBackground(round(CHIP_BG,CY,14));
    open.setPadding(dp(12),dp(6),dp(12),dp(6));
    r.addView(open);
    c.addView(r);
    c.setOnClickListener(v->openShortcut(sc));
    return c;
  }
  Set<String> sysFavs(){
    try{return new HashSet<>(prefs.getStringSet("sys_favs",new HashSet<>()));}
    catch(Exception e){return new HashSet<>();}
  }
  List<String> sysRecent(){return Logic.parseIdList(prefs.getString("sys_recent",""));}
  void openShortcut(final Logic.Shortcut sc){
    if(sc==null)return;
    final String title=sc.title(ar);
    safeRun(T("النظام","System"),()->{
      if(sc.id.equals("storage")){
        recordRecent(sc.id);
        openStorageScreen();
        return;
      }
      if(sc.id.equals("developer")){
        boolean devOn=Settings.Global.getInt(getContentResolver(),
          Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,0)==1;
        if(!devOn){
          StringBuilder det=new StringBuilder();
          boolean opened=tryOpenSettings(new String[]{
            Settings.ACTION_DEVICE_INFO_SETTINGS,Settings.ACTION_SETTINGS},det);
          if(opened)recordRecent(sc.id);
          showBanner(T("خيارات المطور غير مفعّلة بعد، ففتحنا «حول الهاتف». اضغط «رقم البناء» 7 مرات لتفعيلها، ثم ارجع إلى هنا.",
                       "Developer options are not enabled yet — opened About phone: tap Build number 7 times to enable, then come back"),
                     opened?3:1,det.toString().trim());
          return;
        }
      }
      java.util.Set<String> resolvable=new java.util.HashSet<>();
      for(String a:sc.actions){
        try{if(getPackageManager().resolveActivity(new Intent(a),0)!=null)resolvable.add(a);}
        catch(Exception ignored){}
      }
      String chosen=Logic.firstResolvable(sc.actions,resolvable);
      StringBuilder det=new StringBuilder();
      if(chosen==null||!tryOpenSettings(new String[]{chosen},det)){
        showBanner(T("ما قدرنا نفتح «"+title+"» على هاتفك الآن. جرّب قسمًا آخر، أو افتح الإعدادات العامة من هاتفك.","We could not open \""+title+"\" on your phone just now. Try another section, or open your phone settings."),
                   1,det.toString().trim());
        return;
      }
      recordRecent(sc.id);
      if(!chosen.equals(sc.actions[0]))
        showBanner(T("هذا القسم غير موجود مباشرة في هاتفك، ففتحنا «"
                       +Logic.actionLabel(chosen,true)+"» بدلًا منه.",
                     "\""+title+"\" is not directly on your phone, so we opened \""
                       +Logic.actionLabel(chosen,false)+"\" instead."),3,null);
    });
  }
  void recordRecent(String id){
    try{prefs.edit().putString("sys_recent",
      Logic.joinIdList(Logic.pushRecent(sysRecent(),id,6))).apply();}
    catch(Exception ignored){}
  }
  View systemView(){
    LinearLayout page=col();page.setPadding(0,dp(6),0,dp(20));
    LinearLayout intro=card();intro.setBackground(grad(HERO1,HERO2,HERO_LINE,24));
    intro.addView(tv(T("النظام","System"),20,TX,true));
    intro.addView(tv(T("كل بطاقة تفتح قسمها الحقيقي في إعدادات هاتفك، والتغيير يتم هناك — ابحث أو صفِّ بالمجموعات أو ثبّت مفضلتك بالنجمة.",
      "Every card opens its real section in your phone's settings, where the change happens — search, filter by group, or pin favourites with the star."),13,MUT,false));
    page.addView(intro);
    // Instant actions: work here, no grant. Hidden while searching/filtering.
    sysInstantHost=col();page.addView(sysInstantHost);
    sysInstantHost.addView(sectionTitle(T("يعمل فورًا هنا","Works right here")));
    addSystemCard(sysInstantHost,T("المزامنة التلقائية","Auto-sync"),()->{
      LinearLayout c=card();c.setClickable(true);pressScale(c);
      c.setBackground(ripple(grad(CARD2,CARD,LINE,22),22));
      LinearLayout r=row();r.addView(iconChipKind("sync",CY,48));
      LinearLayout mid=col();mid.setPadding(dp(12),0,dp(8),0);
      mid.addView(tv(T("المزامنة التلقائية بالخلفية","Background auto-sync"),16,TX,true));
      mid.addView(tv(T("إيقافها يوفّر البيانات والبطارية — تبديل حقيقي في مكانه",
        "Turning it off saves data & battery — a real toggle, in place"),12,MUT,false));
      sysSyncStateTv=tv("",12,CY,true);mid.addView(sysSyncStateTv);
      r.addView(mid,new LinearLayout.LayoutParams(0,-2,1));
      sysSyncToggle=new ToggleView(ContentResolver.getMasterSyncAutomatically());
      r.addView(sysSyncToggle);c.addView(r);
      c.setOnClickListener(v->safeRun(T("المزامنة","sync"),()->{
        boolean cur=ContentResolver.getMasterSyncAutomatically();
        ContentResolver.setMasterSyncAutomatically(!cur);
        boolean now=ContentResolver.getMasterSyncAutomatically();
        refreshSystemLive();
        showBanner(now==!cur?T("المزامنة الآن "+(now?"تعمل":"متوقفة")+".",
                               "Sync is now "+(now?"on":"off")+".")
                            :T("الهاتف لم يغيّر المزامنة الآن. جرّب مرة أخرى بعد لحظة.","Your phone did not change sync just now. Try again in a moment."),
                   now==!cur?0:1,null);
      }));
      return c;
    });
    addSystemCard(sysInstantHost,T("حماية حظر البيانات","Data-blocking protection"),()->{
      LinearLayout c=card();
      LinearLayout r=row();r.addView(iconChipKind("shield",GN,48));
      LinearLayout mid=col();mid.setPadding(dp(12),0,dp(8),0);
      mid.addView(tv(T("حماية حظر البيانات","Data-blocking protection"),16,TX,true));
      sysProtectStateTv=tv("",12,MUT,false);mid.addView(sysProtectStateTv);
      r.addView(mid,new LinearLayout.LayoutParams(0,-2,1));
      sysProtectBtn=btn("",GN,0xFF06281A);
      sysProtectBtn.setOnClickListener(v->toggleProtection());
      r.addView(sysProtectBtn);c.addView(r);
      return c;
    });
    addSystemCard(sysInstantHost,T("مسح كاش My Phone","Clear My Phone cache"),()->{
      LinearLayout c=card();c.setClickable(true);pressScale(c);
      c.setBackground(ripple(grad(CARD2,CARD,LINE,22),22));
      LinearLayout r=row();r.addView(iconChipKind("trash",AM,48));
      LinearLayout mid=col();mid.setPadding(dp(12),0,dp(8),0);
      mid.addView(tv(T("مسح كاش My Phone","Clear My Phone cache"),16,TX,true));
      sysCacheTv=tv(T("يمسح كاش هذا التطبيق فقط، ويعرض البايتات الحقيقية",
        "Clears only this app's cache, showing the real bytes"),12,MUT,false);
      mid.addView(sysCacheTv);
      r.addView(mid,new LinearLayout.LayoutParams(0,-2,1));
      TextView act=tv(T("مسح","Clear"),13,AM,true);
      act.setBackground(round(BANNER_WARN,AM,14));act.setPadding(dp(12),dp(6),dp(12),dp(6));
      r.addView(act);c.addView(r);
      c.setOnClickListener(v->safeRun(T("مسح الكاش","cache clear"),()->{
        long freed=clearCache(getCacheDir())+clearCache(getExternalCacheDir());
        if(sysCacheTv!=null)sysCacheTv.setText(T("آخر مسح: ","Last clear: ")+Logic.fmtBytes(freed));
        showBanner(T("تم مسح كاش My Phone: "+Logic.fmtBytes(freed),
                     "My Phone cache cleared: "+Logic.fmtBytes(freed)),0,null);
      }));
      return c;
    });
    addSystemCard(sysInstantHost,T("استهلاك اليوم","Today's usage"),()->{
      LinearLayout c=card();c.setClickable(true);pressScale(c);
      c.setBackground(ripple(grad(CARD2,CARD,LINE,22),22));
      LinearLayout r=row();r.addView(iconChipKind("chart",LI,48));
      LinearLayout mid=col();mid.setPadding(dp(12),0,dp(8),0);
      mid.addView(tv(T("استهلاك اليوم","Today's usage"),16,TX,true));
      sysUsageTv=tv("",12,MUT,false);mid.addView(sysUsageTv);
      r.addView(mid,new LinearLayout.LayoutParams(0,-2,1));
      TextView act=tv(T("فتح ‹","Open ›"),13,CY,true);
      act.setBackground(round(CHIP_BG,CY,14));act.setPadding(dp(12),dp(6),dp(12),dp(6));
      r.addView(act);c.addView(r);
      c.setOnClickListener(v->usageDetailSheet());
      return c;
    });
    // search + group chips + favourites/recent + grouped catalog.
    LinearLayout searchCard=card();searchCard.setPadding(dp(14),dp(8),dp(14),dp(8));
    final EditText search=new EditText(this);
    search.setHint(T("ابحث في الإعدادات… مثال: بصمة، VPN، بطارية","Search settings… e.g. fingerprint, VPN, battery"));
    search.setTextColor(TX);search.setHintTextColor(MUT);search.setTextSize(15);
    search.setSingleLine(true);search.setBackgroundColor(Color.TRANSPARENT);
    if(!sysQuery.isEmpty())search.setText(sysQuery);
    search.addTextChangedListener(new TextWatcher(){
      public void beforeTextChanged(CharSequence c,int a,int b,int d){}
      public void onTextChanged(CharSequence c,int a,int b,int d){
        sysQuery=c==null?"":c.toString();renderSystemList(true);}
      public void afterTextChanged(Editable e){}
    });
    searchCard.addView(search);page.addView(searchCard);
    HorizontalScrollView chipScroll=new HorizontalScrollView(this);
    chipScroll.setHorizontalScrollBarEnabled(false);
    sysChipHost=row();sysChipHost.setPadding(dp(12),dp(2),dp(12),dp(2));
    chipScroll.addView(sysChipHost);page.addView(chipScroll);
    String[] chipIds={"all","fav","recent","permissions","usage","networks","system"};
    sysChips.clear();
    for(final String gid:chipIds){
      Button chip=btn(Logic.groupName(gid,ar),CARD,TX);
      chip.setTextSize(13);chip.setMinHeight(dp(42));chip.setMinimumHeight(dp(42));
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);
      lp.setMargins(dp(3),0,dp(3),0);chip.setLayoutParams(lp);
      chip.setOnClickListener(v->{sysGroup=gid;refreshSysChips();renderSystemList(true);});
      sysChips.put(gid,chip);sysChipHost.addView(chip);
    }
    refreshSysChips();
    sysCountTv=tv("",12,MUT,false);sysCountTv.setPadding(dp(16),dp(4),dp(16),dp(0));
    page.addView(sysCountTv);
    sysListHost=col();page.addView(sysListHost);
    renderSystemList(false);
    ScrollView sv=scroll(page);tabScrolls[2]=sv;
    refreshSystemLive();
    return sv;
  }
  void refreshSysChips(){
    for(Map.Entry<String,Button> e:sysChips.entrySet()){
      boolean on=e.getKey().equals(sysGroup);
      e.getValue().setTextColor(on?0xFF06281A:TX);
      e.getValue().setBackground(ripple(on?grad(0xFF1ED598,LI,0,16):grad(CARD2,CARD,LINE,16),16));
    }
  }
  void renderSystemList(boolean preserveScroll){
    if(sysListHost==null)return;
    final int keepY=(preserveScroll&&tabScrolls[2]!=null)?tabScrolls[2].getScrollY():-1;
    safeRun(T("النظام","System"),()->{
      boolean browsing=sysGroup.equals("all")&&sysQuery.trim().isEmpty();
      if(sysInstantHost!=null)sysInstantHost.setVisibility(browsing?View.VISIBLE:View.GONE);
      List<Logic.Shortcut> all=Logic.systemShortcuts();
      List<Logic.Shortcut> shown=Logic.filterShortcuts(all,sysQuery,sysGroup,sysFavs(),sysRecent());
      if(sysCountTv!=null)sysCountTv.setText(
        T(shown.size()+" قسمًا",""+shown.size()+" sections")
        +(sysQuery.trim().isEmpty()?"":T(" لبحثك"," for your search")));
      sysListHost.removeAllViews();
      if(shown.isEmpty()){
        LinearLayout empty=card();
        empty.addView(tv(sysGroup.equals("fav")
          ?T("لا مفضلة بعد — اضغط نجمة أي بطاقة لتثبيتها هنا","No favourites yet — tap a card's star to pin it here")
          :sysGroup.equals("recent")
          ?T("لم تفتح شيئًا بعد — ما تفتحه سيظهر هنا","Nothing opened yet — what you open will appear here")
          :T("لا نتائج لبحثك — جرّب كلمة أخرى","No results — try another word"),15,TX,true));
        sysListHost.addView(empty);
      }else if(browsing){
        List<Logic.Shortcut> favs=Logic.filterShortcuts(all,"","fav",sysFavs(),sysRecent());
        if(!favs.isEmpty()){
          sysListHost.addView(sectionTitle(T("المفضلة","Favourites")));
          for(Logic.Shortcut sc:favs)
            addSystemCard(sysListHost,sc.title(ar),()->shortcutCard(sc));
        }
        List<Logic.Shortcut> rec=Logic.filterShortcuts(all,"","recent",sysFavs(),sysRecent());
        if(!rec.isEmpty()){
          sysListHost.addView(sectionTitle(T("آخر ما فتحته","Recently opened")));
          for(Logic.Shortcut sc:rec)
            addSystemCard(sysListHost,sc.title(ar),()->shortcutCard(sc));
        }
        String[] order={"permissions","usage","networks","system"};
        for(String g:order){
          sysListHost.addView(sectionTitle(Logic.groupName(g,ar)));
          for(Logic.Shortcut sc:shown)if(sc.group.equals(g))
            addSystemCard(sysListHost,sc.title(ar),()->shortcutCard(sc));
        }
      }else{
        String lastGroup=null;
        for(Logic.Shortcut sc:shown){
          if(!sc.group.equals(lastGroup)){
            lastGroup=sc.group;
            sysListHost.addView(sectionTitle(Logic.groupName(lastGroup,ar)));
          }
          addSystemCard(sysListHost,sc.title(ar),()->shortcutCard(sc));
        }
      }
      if(keepY>=0&&tabScrolls[2]!=null)
        tabScrolls[2].post(()->tabScrolls[2].scrollTo(0,keepY));
    });
  }
  void refreshSystemLive(){
    try{
      if(sysSyncToggle!=null){
        boolean sync=ContentResolver.getMasterSyncAutomatically();
        sysSyncToggle.setOn(sync);
        if(sysSyncStateTv!=null){
          sysSyncStateTv.setText(sync?T("الحالة الآن: تعمل","Now: on"):T("الحالة الآن: متوقفة","Now: off"));
          sysSyncStateTv.setTextColor(sync?CY:GN);
        }
      }
      if(sysProtectStateTv!=null){
        boolean on=BlockVpnService.running;
        int blocked=Store.rules(this).size();
        sysProtectStateTv.setText(on?T("تعمل — "+BlockVpnService.blockedNowCount+" بلا إنترنت الآن من "+blocked+" لها إعدادات","On — "+BlockVpnService.blockedNowCount+" offline now of "+blocked+" with settings")
                                    :T("متوقفة — "+blocked+" تطبيقًا له إعدادات","Off — "+blocked+" apps with settings"));
        sysProtectStateTv.setTextColor(on?GN:AM);
        if(sysProtectBtn!=null){
          sysProtectBtn.setText(on?T("إيقاف","Stop"):T("تشغيل","Start"));
          sysProtectBtn.setTextColor(on?RD:0xFF06281A);
          sysProtectBtn.setBackground(ripple(on?grad(BADGE_BLOCK_BG,BADGE_BLOCK_BG,RD,16):grad(0xFF1ED598,LI,0,16),16));
        }
      }
      if(sysUsageTv!=null){
        sysUsageTv.setText(T("جارٍ قراءة عدّاد النظام…","Reading the system counter…"));
        bg.execute(()->{
          final Logic.UsageSplit split=todayUsageSplit();
          ui.post(()->{
            if(sysUsageTv==null)return;
            sysUsageTv.setText(split==null
              ?T("فعّل وصول الاستخدام لعرضه — اضغط للتفاصيل","Enable Usage access to show it — tap for details")
              :Logic.fmtBytes(split.total())+" · "+usageSplitLine(split)
                +T(" — من عدّاد النظام منذ منتصف الليل، اضغط للتفاصيل",
                   " — from the system counter since midnight, tap for details"));
          });
        });
      }
    }catch(Throwable ignored){}
  }

  // ---------- Storage: our own calm screen, never a crash ----------
  // The system Storage page crashed on the user's phone, so the Storage
  // card opens this in-app screen. Numbers are real: StatFs totals and,
  // with Usage access, StorageStatsManager categories + largest apps.
  void openStorageScreen(){
    safeRun(T("التخزين","Storage"),()->{
      closeStorageScreen();
      LinearLayout overlay=col();overlay.setBackgroundColor(BG);
      LinearLayout top=row();top.setPadding(dp(12),dp(10),dp(12),dp(6));
      Button back=btn(T("› رجوع","‹ Back"),CARD,TX);
      back.setOnClickListener(v->closeStorageScreen());
      top.addView(back);
      LinearLayout tm=col();tm.setPadding(dp(12),0,0,0);
      tm.addView(tv(T("التخزين","Storage"),21,TX,true));
      tm.addView(tv(T("مساحة هاتفك، بأرقام من هاتفك نفسه","Your phone space, in your phone's own numbers"),12,MUT,false));
      top.addView(tm,new LinearLayout.LayoutParams(0,-2,1));
      overlay.addView(top);
      LinearLayout page=col();page.setPadding(0,dp(4),0,dp(20));
      storageStatusTv=tv(T("جارٍ قراءة التخزين…","Reading storage…"),13,MUT,false);
      storageStatusTv.setPadding(dp(16),dp(4),dp(16),dp(4));
      page.addView(storageStatusTv);
      storageBody=col();page.addView(storageBody);
      ScrollView sv=scroll(page);
      overlay.addView(sv,new LinearLayout.LayoutParams(-1,0,1));
      storageOverlay=overlay;
      root.addView(overlay,new FrameLayout.LayoutParams(-1,-1));
      overlay.setAlpha(0f);overlay.setTranslationY(dp(18));
      overlay.animate().alpha(1f).translationY(0).setDuration(240).start();
      loadStorageAsync();
    });
  }
  void closeStorageScreen(){
    if(storageOverlay!=null&&storageOverlay.getParent() instanceof ViewGroup)
      ((ViewGroup)storageOverlay.getParent()).removeView(storageOverlay);
    storageOverlay=null;storageBody=null;storageStatusTv=null;
  }
  @Override public void onBackPressed(){
    if(drawerOpen()){closeDrawer();return;}
    if(permOverlay!=null){closePermissionsReport();return;}
    if(storageOverlay!=null){closeStorageScreen();return;}
    super.onBackPressed();
  }
  static final class StorageAppRow{
    String label,pkg;long total,cache;
    StorageAppRow(String l,String p,long t,long c){label=l;pkg=p;total=t;cache=c;}
  }
  void loadStorageAsync(){
    final LinearLayout body=storageBody;
    if(body==null)return;
    if(storageStatusTv!=null)storageStatusTv.setText(T("جارٍ قراءة التخزين…","Reading storage…"));
    bg.execute(()->{
      long total=0,free=0;
      try{StatFs sf=statFs();total=sf.getTotalBytes();free=sf.getAvailableBytes();}
      catch(Throwable ignored){}
      final long fTotal=total,fFree=free,fUsed=Math.max(0,total-free);
      final boolean usage=hasUsageAccess();
      long appsCat=-1,images=-1,video=-1,audio=-1;
      final List<StorageAppRow> largest=new ArrayList<>();
      if(usage){
        try{
          StorageStatsManager ssm=(StorageStatsManager)getSystemService(STORAGE_STATS_SERVICE);
          java.util.UUID uuid=StorageManager.UUID_DEFAULT;
          UserHandle user=android.os.Process.myUserHandle();
          try{
            StorageStats us=ssm.queryStatsForUser(uuid,user);
            appsCat=us.getAppBytes()+us.getDataBytes()+us.getCacheBytes();
          }catch(Throwable ignored){}
          try{
            ExternalStorageStats es=ssm.queryExternalStatsForUser(uuid,user);
            images=es.getImageBytes();video=es.getVideoBytes();audio=es.getAudioBytes();
          }catch(Throwable ignored){}
          // Largest apps by real per-package stats.
          List<Logic.AppItem> snapshot=new ArrayList<>(apps);
          if(snapshot.isEmpty()){
            PackageManager pm=getPackageManager();
            for(ApplicationInfo ai:pm.getInstalledApplications(0)){
              if(ai.packageName.equals(getPackageName()))continue;
              snapshot.add(new Logic.AppItem(ai.packageName,
                String.valueOf(pm.getApplicationLabel(ai)),"other",
                (ai.flags&ApplicationInfo.FLAG_SYSTEM)!=0));
            }
          }
          for(Logic.AppItem a:snapshot){
            try{
              StorageStats st=ssm.queryStatsForPackage(uuid,a.pkg,user);
              long tot=st.getAppBytes()+st.getDataBytes()+st.getCacheBytes()+st.getExternalCacheBytes();
              if(tot>0)largest.add(new StorageAppRow(a.label,a.pkg,tot,
                st.getCacheBytes()+st.getExternalCacheBytes()));
            }catch(Throwable ignored){}
          }
          Collections.sort(largest,(x,y)->Long.compare(y.total,x.total));
          while(largest.size()>8)largest.remove(largest.size()-1);
        }catch(Throwable ignored){}
      }
      final long fApps=appsCat,fImages=images,fVideo=video,fAudio=audio;
      ui.post(()->{
        if(storageBody!=body)return; // screen closed meanwhile
        safeRun(T("التخزين","Storage"),()->
          renderStorage(body,fTotal,fUsed,fFree,usage,fApps,fImages,fVideo,fAudio,largest));
      });
    });
  }
  void renderStorage(LinearLayout body,long total,long used,long free,boolean usage,
      long appsCat,long images,long video,long audio,List<StorageAppRow> largest){
    body.removeAllViews();
    if(storageStatusTv!=null)storageStatusTv.setText(
      T("آخر قراءة: ","Last read: ")+new SimpleDateFormat("HH:mm:ss",Locale.US).format(new Date()));
    int pct=Logic.storagePct(used,total);
    LinearLayout head=card();head.setBackground(grad(HERO1,HERO2,HERO_LINE,24));
    head.addView(tv(T("المستعمل "+Logic.fmtBytes(used)+" من "+Logic.fmtBytes(total),
                      "Used "+Logic.fmtBytes(used)+" of "+Logic.fmtBytes(total)),18,TX,true));
    head.addView(tv(T("المتاح الآن: "+Logic.fmtBytes(free)+" ("+(100-pct)+"%)",
                      "Free now: "+Logic.fmtBytes(free)+" ("+(100-pct)+"%)"),13,LI,false));
    ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
    bar.setMax(100);bar.setProgress(pct);
    bar.setProgressTintList(android.content.res.ColorStateList.valueOf(pct>=90?RD:pct>=75?AM:CY));
    LinearLayout.LayoutParams blp=new LinearLayout.LayoutParams(-1,dp(12));
    blp.setMargins(0,dp(12),0,dp(4));bar.setLayoutParams(blp);
    head.addView(bar);
    head.addView(tv(storageLine(total,free),12.5f,CY,true));
    head.addView(tv(T("«المقاس» ما يراه النظام فعلًا في قسم بياناتك، و«الاسمي التقريبي» سعة البيع — الفرق محجوز للنظام وأقسامه، وليس مساحة ضائعة منك. الوحدات GiB (خطوات 1024) والاسمي GB كما يُباع الهاتف.",
                      "Measured is what the system sees in your data partition; nominal approx. is the sold size — the difference is reserved for the system and its partitions, not space lost from you. Units are GiB (steps of 1024); nominal is GB as sold."),12,MUT,false));
    body.addView(head);
    if(!usage){
      LinearLayout c=card();
      c.addView(tv(T("تريد تفاصيل أكثر؟","Want more detail?"),16,TX,true));
      c.addView(tv(T("فعّل «وصول الاستخدام» لعرض ما تأخذه التطبيقات والصور والفيديو والصوت، وأكبر التطبيقات حجمًا. بدون التفعيل نعرض الإجمالي فقط، ولا نخترع أرقامًا.",
        "Enable Usage access to see what apps, photos, video and audio take, plus your largest apps. Without it we show totals only and invent nothing."),13,MUT,false));
      Button b=btn(T("تفعيل وصول الاستخدام","Enable Usage access"),GN,0xFF06281A);
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
      lp.setMargins(0,dp(12),0,0);b.setLayoutParams(lp);
      b.setOnClickListener(v->openUsageAccess());
      c.addView(b);body.addView(c);
    }else{
      long other=Logic.storageOther(used,appsCat,images,video,audio);
      LinearLayout cats=card();
      cats.addView(tv(T("أين تذهب المساحة؟","Where does the space go?"),16,TX,true));
      Object[][] rows={
        {"apps",CY,T("التطبيقات وبياناتها","Apps and their data"),appsCat},
        {"photos",AM,T("الصور","Photos"),images},
        {"play",PU,T("الفيديو","Video"),video},
        {"sound",LI,T("الصوت","Audio"),audio},
        {"dots",MUT,T("أشياء أخرى","Other things"),other}};
      for(Object[] r:rows){
        long v=(Long)r[3];
        LinearLayout rowL=row();rowL.setPadding(0,dp(7),0,dp(7));
        rowL.addView(iconChipKind((String)r[0],(Integer)r[1],36));
        TextView lab=tv("  "+r[2],14,TX,false);lab.setMinWidth(dp(96));
        rowL.addView(lab,new LinearLayout.LayoutParams(0,-2,1));
        rowL.addView(tv(v>=0?Logic.fmtBytes(v)+" · "+Logic.storagePct(v,total)+"%":na(),
          13,TX,true));
        cats.addView(rowL);
      }
      cats.addView(tv(T("أرقام الفئات من نظام هاتفك، و«أشياء أخرى» هي باقي المساحة المستعملة.",
        "Category numbers come from your phone system; Other is the rest of the used space."),12,MUT,false));
      body.addView(cats);
      if(!largest.isEmpty()){
        LinearLayout big=card();
        big.addView(tv(T("أكبر التطبيقات حجمًا","Largest apps"),16,TX,true));
        for(StorageAppRow r:largest){
          LinearLayout rowL=row();rowL.setPadding(0,dp(6),0,dp(6));
          ImageView iv=new ImageView(this);loadIconAsync(iv,r.pkg);
          rowL.addView(iv,new LinearLayout.LayoutParams(dp(36),dp(36)));
          LinearLayout mid=col();mid.setPadding(dp(10),0,dp(8),0);
          TextView nm=tv(r.label,14,TX,true);nm.setSingleLine(true);
          nm.setEllipsize(TextUtils.TruncateAt.END);mid.addView(nm);
          mid.addView(tv(T("الكاش: ","Cache: ")+Logic.fmtBytes(r.cache),12,MUT,false));
          rowL.addView(mid,new LinearLayout.LayoutParams(0,-2,1));
          rowL.addView(tv(Logic.fmtBytes(r.total),14,CY,true));
          big.addView(rowL);
        }
        body.addView(big);
      }
    }
    // Actions: refresh, clear our cache, and the system page as a calm
    // secondary option that can never crash this screen.
    LinearLayout actions=col();
    Button refresh=btn(T("تحديث الأرقام","Refresh numbers"),CARD,CY);
    refresh.setOnClickListener(v->loadStorageAsync());
    Button clear=btn(T("مسح كاش My Phone","Clear My Phone cache"),CARD,AM);
    clear.setOnClickListener(v->safeRun(T("مسح الكاش","cache clear"),()->{
      long freed=clearCache(getCacheDir())+clearCache(getExternalCacheDir());
      showBanner(T("تم مسح كاش My Phone: "+Logic.fmtBytes(freed),
                   "My Phone cache cleared: "+Logic.fmtBytes(freed)),0,null);
      loadStorageAsync();
    }));
    Button sys=btn(T("فتح تخزين النظام","Open system storage"),CARD,TX);
    sys.setOnClickListener(v->safeRun(T("تخزين النظام","system storage"),()->{
      StringBuilder det=new StringBuilder();
      String[] chain={Settings.ACTION_INTERNAL_STORAGE_SETTINGS,
        Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS,Settings.ACTION_SETTINGS};
      java.util.Set<String> resolvable=new java.util.HashSet<>();
      for(String a:chain){
        try{if(getPackageManager().resolveActivity(new Intent(a),0)!=null)resolvable.add(a);}
        catch(Throwable ignored){}
      }
      String chosen=Logic.firstResolvable(chain,resolvable);
      if(chosen==null||!tryOpenSettings(new String[]{chosen},det)){
        showBanner(T("صفحة تخزين النظام ما فتحت على هاتفك الآن، ولا مشكلة — أرقامك كلها هنا في هذه الشاشة.",
                     "The system storage page did not open on your phone just now — no problem, all your numbers are here on this screen."),
                   3,det.toString().trim());
      }else if(!chosen.equals(chain[0])){
        showBanner(T("صفحة التخزين المباشرة غير موجودة في هاتفك، ففتحنا «"
                       +Logic.actionLabel(chosen,true)+"» بدلًا منها.",
                     "The direct storage page is not on your phone, so we opened \""
                       +Logic.actionLabel(chosen,false)+"\" instead."),3,null);
      }
    }));
    for(Button b:new Button[]{refresh,clear,sys}){
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
      lp.setMargins(dp(14),dp(4),dp(14),dp(4));b.setLayoutParams(lp);
      actions.addView(b);
    }
    body.addView(actions);
  }


  // ---------- Device ----------
}
