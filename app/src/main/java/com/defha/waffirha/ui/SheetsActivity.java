package com.defha.waffirha.ui;

import android.app.Dialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Camera;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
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
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import com.defha.waffirha.core.Logic;
import com.defha.waffirha.core.RuleLogic;
import com.defha.waffirha.data.Store;
import com.defha.waffirha.protection.BlockVpnService;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;







/** Bottom sheets: per-app settings, profiles, permissions report,
 *  backup and appearance. */
public abstract class SheetsActivity extends DeviceEvalActivity {
  View choiceRow(String title,String[] labels,final String[] values,String current,
      final java.util.function.Consumer<String> cb){
    LinearLayout wrap=col();wrap.setPadding(0,dp(10),0,0);
    if(title!=null&&!title.isEmpty())wrap.addView(tv(title,14,TX,true));
    LinearLayout r=row();r.setPadding(0,dp(6),0,0);
    final Button[] btns=new Button[labels.length];
    final String[] sel={current};
    for(int i=0;i<labels.length;i++){
      final String val=values[i];
      Button b=btn(labels[i],CARD,TX);b.setTextSize(12.5f);
      b.setMinHeight(dp(46));b.setMinimumHeight(dp(46));
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
      lp.setMargins(dp(3),0,dp(3),0);b.setLayoutParams(lp);
      btns[i]=b;
      b.setOnClickListener(v->{sel[0]=val;
        for(int j=0;j<btns.length;j++){
          boolean on=values[j].equals(sel[0]);
          btns[j].setTextColor(on?0xFF06281A:TX);
          btns[j].setBackground(ripple(on?grad(0xFF1ED598,LI,0,16):grad(CARD2,CARD,LINE,16),16));
        }
        cb.accept(val);});
      r.addView(b);
    }
    for(int j=0;j<btns.length;j++){
      boolean on=values[j].equals(current);
      btns[j].setTextColor(on?0xFF06281A:TX);
      btns[j].setBackground(ripple(on?grad(0xFF1ED598,LI,0,16):grad(CARD2,CARD,LINE,16),16));
    }
    wrap.addView(r);
    return wrap;
  }
  View toggleRow(String title,String desc,boolean initial,
      final java.util.function.Consumer<Boolean> cb){
    LinearLayout r=row();r.setPadding(0,dp(10),0,dp(2));r.setClickable(true);
    LinearLayout mid=col();
    mid.addView(tv(title,14,TX,true));
    if(desc!=null&&!desc.isEmpty())mid.addView(tv(desc,12,MUT,false));
    r.addView(mid,new LinearLayout.LayoutParams(0,-2,1));
    final ToggleView t=new ToggleView(initial);r.addView(t);
    r.setOnClickListener(v->{t.setOn(!t.on);cb.accept(t.on);});
    return r;
  }
  View daysRow(int mask,final java.util.function.Consumer<Integer> cb){
    LinearLayout wrap=col();wrap.setPadding(0,dp(8),0,0);
    wrap.addView(tv(T("الأيام","Days"),13,TX,true));
    LinearLayout r=row();r.setPadding(0,dp(6),0,0);
    String[] names=ar?new String[]{"أحد","اثنين","ثلاثاء","أربعاء","خميس","جمعة","سبت"}
                     :new String[]{"Su","Mo","Tu","We","Th","Fr","Sa"};
    final int[] cur={mask};
    final Button[] btns=new Button[7];
    for(int i=0;i<7;i++){
      final int bit=1<<i;
      Button b=btn(names[i],CARD,TX);b.setTextSize(11);
      b.setMinHeight(dp(42));b.setMinimumHeight(dp(42));
      b.setPadding(dp(2),dp(6),dp(2),dp(6));
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
      lp.setMargins(dp(2),0,dp(2),0);b.setLayoutParams(lp);
      btns[i]=b;
      b.setOnClickListener(v->{
        cur[0]^=bit;if(cur[0]==0)cur[0]=bit;
        for(int j=0;j<7;j++){
          boolean on=(cur[0]&(1<<j))!=0;
          btns[j].setTextColor(on?0xFF06281A:TX);
          btns[j].setBackground(ripple(on?grad(0xFF1ED598,LI,0,14):grad(CARD2,CARD,LINE,14),14));
        }
        cb.accept(cur[0]);});
      r.addView(b);
    }
    for(int j=0;j<7;j++){
      boolean on=(mask&(1<<j))!=0;
      btns[j].setTextColor(on?0xFF06281A:TX);
      btns[j].setBackground(ripple(on?grad(0xFF1ED598,LI,0,14):grad(CARD2,CARD,LINE,14),14));
    }
    wrap.addView(r);
    return wrap;
  }
  View timeRow(String label,int minute,final java.util.function.Consumer<Integer> cb){
    LinearLayout r=row();r.setPadding(0,dp(8),0,0);
    TextView tlab=tv(label,13,TX,true);tlab.setMinWidth(dp(96));
    r.addView(tlab,new LinearLayout.LayoutParams(0,-2,1));
    final Button b=btn(RuleLogic.fmtMinute(minute),CARD,CY);b.setTextSize(14);
    final int[] cur={minute};
    b.setOnClickListener(v->{
      TimePickerDialog d=new TimePickerDialog(this,(view,h,m)->{
        cur[0]=h*60+m;b.setText(RuleLogic.fmtMinute(cur[0]));cb.accept(cur[0]);
      },cur[0]/60,cur[0]%60,true);
      d.show();
    });
    r.addView(b);
    return r;
  }
  String reasonText(String reason){
    if(reason==null)return "";
    if(reason.equals("limit"))return T("بلغ حدّه اليومي","Reached its daily limit");
    if(reason.equals("always"))return T("محظور دائمًا باختيارك","Always blocked, as you chose");
    if(reason.equals("network"))return T("الشبكة الحالية ليست المسموحة له","Current network is not the one allowed for it");
    if(reason.equals("needs-usage-access"))return T("يحتاج وصول الاستخدام ليعرف متى تفتحه","Needs Usage access to know when you open it");
    if(reason.equals("not-open"))return T("ليس مفتوحًا الآن","Not open right now");
    if(reason.equals("open"))return T("مفتوح الآن","Open right now");
    if(reason.startsWith("profile:"))return T("ملف "+Store.profileName(reason.substring(8),true)+" يعمل",
      "The "+Store.profileName(reason.substring(8),false)+" profile is on");
    if(reason.equals("schedule")||reason.equals("global-schedule"))
      return T("داخل وقت الحظر المجدول","Inside its scheduled block time");
    if(reason.equals("outside-schedule"))return T("خارج وقت الحظر","Outside its block time");
    return T("مسموح","Allowed");
  }
  String currentStateText(RuleLogic.AppRule rule){
    Calendar now=Calendar.getInstance();
    RuleLogic.Ctx c=new RuleLogic.Ctx();
    c.dayOfWeek=now.get(Calendar.DAY_OF_WEEK);
    c.minuteOfDay=now.get(Calendar.HOUR_OF_DAY)*60+now.get(Calendar.MINUTE);
    c.nowMs=System.currentTimeMillis();
    c.foreground=Store.foregroundPackage(this,System.currentTimeMillis()-10*60*1000L);
    c.network=Store.networkType(this);
    c.activeProfiles=Store.activeProfiles(this,now);
    c.usageAccess=hasUsageAccess();
    c.globalSchedEnabled=prefs.getBoolean("global_sched",false);
    c.globalDays=prefs.getInt("global_days",127);
    c.globalStart=prefs.getInt("global_start",1320);
    c.globalEnd=prefs.getInt("global_end",420);
    RuleLogic.Decision d=RuleLogic.decide(rule,c);
    if(!BlockVpnService.running)
      return T("الحماية متوقفة، فلا حظر الآن. عند تشغيلها: ","Protection is off, so nothing is blocked now. When on: ")
        +(d.blocked?T("سيكون بلا إنترنت (","it will be offline (")+reasonText(d.reason)+")"
                   :T("سيكون مسموحًا (","it will be allowed (")+reasonText(d.reason)+")");
    return d.blocked?T("الآن: بلا إنترنت — ","Now: offline — ")+reasonText(d.reason)
                    :T("الآن: مسموح — ","Now: allowed — ")+reasonText(d.reason);
  }
  void appSettingsSheet(final Logic.AppItem app){
    safeRun(T("إعدادات التطبيق","app settings"),()->{
      final RuleLogic.AppRule rule=Store.rule(this,app.pkg).copy();
      LinearLayout c=col();
      LinearLayout head=row();
      ImageView iv=new ImageView(this);loadIconAsync(iv,app.pkg);
      head.addView(iv,new LinearLayout.LayoutParams(dp(52),dp(52)));
      LinearLayout hm=col();hm.setPadding(dp(12),0,0,0);
      hm.addView(tv(app.label,19,TX,true));
      hm.addView(tv(catName(app.cat)
        +(app.usage>=0?" · "+Logic.fmtBytes(app.usage)+T(" خلال 30 يومًا"," in 30 days"):"")
        +" · "+Store.modeName(rule.mode,ar),12,MUT,false));
      head.addView(hm,new LinearLayout.LayoutParams(0,-2,1));
      c.addView(head);
      TextView state=tv(currentStateText(rule),13,CY,true);
      state.setPadding(0,dp(10),0,0);c.addView(state);
      // Mode: four big calm choices.
      c.addView(tv(T("وضع الإنترنت لهذا التطبيق","Internet mode for this app"),15,TX,true));
      String[][] modes={
        {"allow",T("مسموح دائمًا","Always allowed"),T("يعمل كالمعتاد في كل وقت","Works as usual, all the time")},
        {"block",T("محظور دائمًا","Always blocked"),T("بلا إنترنت ما دامت الحماية تعمل","No internet while protection is on")},
        {"open",T("مسموح عند الفتح فقط","Only while open"),T("يشتغل وأنت فاتحه، وينحظر عند الخروج منه","Works while you are in it, blocked when you leave")},
        {"schedule",T("حسب الجدول والملفات","By schedule & profiles"),T("ينحظر في أوقاتك وملفات دراسة/عمل/نوم","Blocked in your times and study/work/sleep profiles")}};
      final Button[] modeBtns=new Button[4];
      final LinearLayout graceHost=col();
      final LinearLayout usageWarn=col();
      for(int i=0;i<4;i++){
        final String val=modes[i][0];
        Button b=btn("",CARD,TX);b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        b.setText(modes[i][1]+"\n"+modes[i][2]);b.setTextSize(13.5f);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.setMargins(0,dp(4),0,dp(4));b.setLayoutParams(lp);
        modeBtns[i]=b;c.addView(b);
      }
      Runnable paintModes=()->{
        for(int i=0;i<4;i++){
          boolean on=modes[i][0].equals(rule.mode);
          modeBtns[i].setTextColor(on?0xFF06281A:TX);
          modeBtns[i].setBackground(ripple(on?grad(0xFF1ED598,LI,0,16):grad(CARD2,CARD,LINE,16),16));
        }
        graceHost.setVisibility("open".equals(rule.mode)?View.VISIBLE:View.GONE);
        usageWarn.setVisibility("open".equals(rule.mode)&&!hasUsageAccess()?View.VISIBLE:View.GONE);
        state.setText(currentStateText(rule));
      };
      for(int i=0;i<4;i++){
        final String val=modes[i][0];
        modeBtns[i].setOnClickListener(v->{rule.mode=val;paintModes.run();});
      }
      graceHost.addView(choiceRow(T("مهلة بعد الخروج قبل الحظر","Grace after leaving, before blocking"),
        new String[]{T("فورًا","At once"),T("دقيقة","1 minute"),T("5 دقائق","5 minutes")},
        new String[]{"0","1","5"},String.valueOf(rule.graceMin),
        v->rule.graceMin=Integer.parseInt(v)));
      c.addView(graceHost);
      usageWarn.addView(tv(T("هذا الوضع يحتاج «وصول الاستخدام» ليعرف متى تفتح التطبيق. حتى تفعّله سيبقى التطبيق محظورًا، ولن نسمح له بصمت.",
        "This mode needs Usage access to know when you open the app. Until you enable it the app stays blocked; we will not quietly allow it."),13,AM,false));
      Button ua=btn(T("فتح وصول الاستخدام","Open Usage access"),CARD,CY);
      ua.setOnClickListener(v->openUsageAccess());
      LinearLayout.LayoutParams ualp=new LinearLayout.LayoutParams(-1,-2);
      ualp.setMargins(0,dp(8),0,0);ua.setLayoutParams(ualp);
      usageWarn.addView(ua);
      usageWarn.setPadding(0,dp(10),0,0);
      c.addView(usageWarn);
      c.addView(choiceRow(T("على أي شبكة يعمل؟","On which network may it work?"),
        new String[]{T("الاثنتان","Both"),"Wi-Fi",T("بيانات الجوال","Mobile data")},
        new String[]{"both","wifi","mobile"},rule.net,v->rule.net=v));
      // Own schedule.
      final LinearLayout schedHost=col();
      c.addView(toggleRow(T("جدول حظر خاص بهذا التطبيق","This app's own block schedule"),
        T("ينحظر في الأيام والساعات التي تختارها (بوضع «حسب الجدول»)",
          "Blocked on the days and hours you pick (in Scheduled mode)"),
        rule.schedEnabled,on->{rule.schedEnabled=on;
          schedHost.setVisibility(on?View.VISIBLE:View.GONE);}));
      schedHost.addView(daysRow(rule.daysMask,v->rule.daysMask=v));
      schedHost.addView(timeRow(T("يبدأ الحظر","Block starts"),rule.startMin,v->rule.startMin=v));
      schedHost.addView(timeRow(T("ينتهي الحظر","Block ends"),rule.endMin,v->rule.endMin=v));
      schedHost.setVisibility(rule.schedEnabled?View.VISIBLE:View.GONE);
      c.addView(schedHost);
      // Daily limit.
      TextView limTitle=tv(T("حدّ بيانات يومي (ميجابايت، 0 = بلا حد)","Daily data limit (MB, 0 = no limit)"),14,TX,true);
      limTitle.setPadding(0,dp(14),0,dp(6));c.addView(limTitle);
      final EditText lim=new EditText(this);
      lim.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
      lim.setText(String.valueOf(rule.limitMb));
      lim.setTextColor(TX);lim.setHintTextColor(MUT);
      lim.setBackground(round(CARD,LINE,14));lim.setPadding(dp(14),dp(10),dp(14),dp(10));
      c.addView(lim);
      c.addView(choiceRow(T("عند بلوغ الحد","When the limit is reached"),
        new String[]{T("تنبيه فقط","Just notify me"),T("حظر لبقية اليوم","Block for today")},
        new String[]{"notify","block"},rule.limitAction,v->rule.limitAction=v));
      c.addView(tv(T("نفحص الاستهلاك كل بضع دقائق من أرقام هاتفك، فيصل التنبيه بعد بلوغ الحد بقليل لا في اللحظة نفسها. يحتاج وصول الاستخدام.",
        "We check usage every few minutes from your phone's own numbers, so the notice arrives a little after the limit, not the same second. Needs Usage access."),12,MUT,false));
      c.addView(toggleRow(T("أعلمني عند تغيّر حالته","Tell me when its state changes"),
        T("إشعار هادئ عند حظره أو عودة الإنترنت إليه","A quiet notice when it is blocked or allowed again"),
        rule.notifyChange,on->rule.notifyChange=on));
      TextView profTitle=tv(T("ينتمي إلى ملفات","Belongs to profiles"),14,TX,true);
      profTitle.setPadding(0,dp(14),0,0);c.addView(profTitle);
      for(final String pid:RuleLogic.PROFILE_IDS){
        c.addView(toggleRow(Store.profileName(pid,ar),
          T("عند عمل الملف ينحظر بوضع «حسب الجدول»","Blocked while the profile is on, in Scheduled mode"),
          rule.inProfile(pid),on->rule.setProfile(pid,on)));
      }
      TextView prio=tv(T("ترتيب الأولوية ببساطة: حدّ البيانات (إن اخترت الحظر) ووضع التطبيق الصريح أولًا، ثم الملف النشط، ثم الجداول. واختيار الشبكة يعمل كلما كان التطبيق مسموحًا.",
        "Priority, simply: the data limit (if you chose blocking) and the app's explicit mode first, then the active profile, then schedules. The network choice applies whenever the app would be allowed."),12,MUT,false);
      prio.setPadding(0,dp(14),0,0);c.addView(prio);
      final Dialog[] holder=new Dialog[1];
      Button save=btn(T("حفظ إعدادات "+app.label,"Save "+app.label+" settings"),GN,0xFF06281A);
      save.setTextSize(15);
      LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(-1,dp(54));
      slp.setMargins(0,dp(16),0,dp(6));save.setLayoutParams(slp);
      save.setOnClickListener(v->safeRun(T("حفظ الإعدادات","saving settings"),()->{
        try{rule.limitMb=Math.max(0,Integer.parseInt(lim.getText().toString().trim()));}
        catch(Exception e){rule.limitMb=0;}
        Store.saveRule(this,rule);
        app.mode=rule.mode;app.blocked=!rule.mode.equals("allow");
        holder[0].dismiss();
        refreshData();refreshHomeLive();refreshEngine();
        if("open".equals(rule.mode)&&!hasUsageAccess())
          showBanner(T("حُفظت الإعدادات. فعّل وصول الاستخدام ليعمل «مسموح عند الفتح»؛ وحتى ذلك الحين يبقى التطبيق محظورًا.",
                       "Saved. Enable Usage access for While-open to work; until then the app stays blocked."),3,null);
        else if(app.critical&&"block".equals(rule.mode))
          showBanner(T("حُفظت الإعدادات. انتبه: هذا تطبيق مهم للهاتف، وحظر إنترنت قد يوقف بعض خدماته.",
                       "Saved. Note: this is an important phone app; blocking its internet may stop some services."),3,null);
        else
          showBanner(T("حُفظت إعدادات "+app.label+": "+Store.modeName(rule.mode,true)
                       +(BlockVpnService.running?"، وطُبّقت الآن.":" — شغّل الحماية لتطبيقها."),
                       "Saved "+app.label+": "+Store.modeName(rule.mode,false)
                       +(BlockVpnService.running?", applied now.":" — start protection to apply it.")),0,null);
      }));
      c.addView(save);
      Button reset=btn(T("إعادة هذا التطبيق للوضع العادي","Reset this app to normal"),CARD,MUT);
      reset.setOnClickListener(v->safeRun(T("إعادة الإعدادات","reset"),()->{
        Store.saveRule(this,new RuleLogic.AppRule(app.pkg));
        app.mode="allow";app.blocked=false;
        holder[0].dismiss();refreshData();refreshHomeLive();refreshEngine();
        showBanner(T("عاد "+app.label+" للوضع العادي المسموح.",""+app.label+" is back to normal, allowed."),0,null);
      }));
      c.addView(reset);
      paintModes.run();
      holder[0]=bottomSheet(T("إعدادات تطبيق","App settings"),c);
    });
  }
  void profilesSheet(){
    safeRun(T("الملفات والجدولة","profiles & schedule"),()->{
      LinearLayout c=col();
      c.addView(tv(T("الملف يجمع تطبيقات بوضع «حسب الجدول» ويحظرها معًا. فعّله يدويًا من هنا أو من الرئيسية، أو اجعله يعمل بجدول تلقائي.",
        "A profile gathers Scheduled-mode apps and blocks them together. Turn it on by hand here or on Home, or let it run on its own schedule."),13,MUT,false));
      final Map<String,RuleLogic.Profile> profs=Store.profiles(this);
      Map<String,RuleLogic.AppRule> rules=Store.rules(this);
      for(final String pid:RuleLogic.PROFILE_IDS){
        final RuleLogic.Profile pr=profs.get(pid);
        int count=0;for(RuleLogic.AppRule r:rules.values())if(r.inProfile(pid))count++;
        LinearLayout card=col();card.setBackground(grad(CARD2,CARD,LINE,20));
        card.setPadding(dp(14),dp(12),dp(14),dp(12));
        LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(-1,-2);
        clp.setMargins(0,dp(10),0,0);card.setLayoutParams(clp);
        card.addView(tv(Store.profileName(pid,ar)+" · "
          +T(count+" تطبيقًا",count+" apps"),17,TX,true));
        card.addView(toggleRow(T("يعمل الآن (يدوي)","On now (manual)"),"",
          pid.equals(prefs.getString("active_profile","")),on->{
            prefs.edit().putString("active_profile",on?pid:"").apply();
            refreshEngine();renderHomeProfiles();
          }));
        final LinearLayout autoHost=col();
        card.addView(toggleRow(T("جدول تلقائي","Automatic schedule"),
          T("يبدأ وينتهي وحده في الأيام والساعات التالية","Starts and ends by itself on these days and hours"),
          pr.autoEnabled,on->{pr.autoEnabled=on;Store.saveProfiles(this,profs);
            autoHost.setVisibility(on?View.VISIBLE:View.GONE);refreshEngine();}));
        autoHost.addView(daysRow(pr.daysMask,v->{pr.daysMask=v;Store.saveProfiles(this,profs);refreshEngine();}));
        autoHost.addView(timeRow(T("يبدأ","Starts"),pr.startMin,v->{pr.startMin=v;Store.saveProfiles(this,profs);refreshEngine();}));
        autoHost.addView(timeRow(T("ينتهي","Ends"),pr.endMin,v->{pr.endMin=v;Store.saveProfiles(this,profs);refreshEngine();}));
        autoHost.setVisibility(pr.autoEnabled?View.VISIBLE:View.GONE);
        card.addView(autoHost);
        Button appsBtn=btn(T("اختيار تطبيقات هذا الملف","Choose this profile's apps"),CARD,CY);
        LinearLayout.LayoutParams alp=new LinearLayout.LayoutParams(-1,-2);
        alp.setMargins(0,dp(10),0,0);appsBtn.setLayoutParams(alp);
        appsBtn.setOnClickListener(v->profileAppsSheet(pid));
        card.addView(appsBtn);
        c.addView(card);
      }
      // Global scheduled blocking.
      LinearLayout g=col();g.setBackground(grad(CARD2,CARD,LINE,20));
      g.setPadding(dp(14),dp(12),dp(14),dp(12));
      LinearLayout.LayoutParams glp=new LinearLayout.LayoutParams(-1,-2);
      glp.setMargins(0,dp(10),0,0);g.setLayoutParams(glp);
      g.addView(tv(T("حظر مجدول عام","General scheduled blocking"),17,TX,true));
      g.addView(tv(T("في هذا الوقت تنحظر كل التطبيقات بوضع «حسب الجدول»، حتى دون ملف.",
        "During this time every Scheduled-mode app is blocked, even without a profile."),12,MUT,false));
      final LinearLayout gHost=col();
      g.addView(toggleRow(T("مفعّل","Enabled"),"",prefs.getBoolean("global_sched",false),on->{
        prefs.edit().putBoolean("global_sched",on).apply();
        gHost.setVisibility(on?View.VISIBLE:View.GONE);refreshEngine();}));
      gHost.addView(daysRow(prefs.getInt("global_days",127),v->{
        prefs.edit().putInt("global_days",v).apply();refreshEngine();}));
      gHost.addView(timeRow(T("يبدأ الحظر","Block starts"),prefs.getInt("global_start",1320),v->{
        prefs.edit().putInt("global_start",v).apply();refreshEngine();}));
      gHost.addView(timeRow(T("ينتهي الحظر","Block ends"),prefs.getInt("global_end",420),v->{
        prefs.edit().putInt("global_end",v).apply();refreshEngine();}));
      gHost.setVisibility(prefs.getBoolean("global_sched",false)?View.VISIBLE:View.GONE);
      g.addView(gHost);
      c.addView(g);
      TextView prio=tv(T("ترتيب الأولوية: وضع التطبيق الصريح أولًا (مسموح/محظور دائمًا وعند الفتح)، ثم الملف النشط، ثم الجداول. وحدّ البيانات إن اخترت «حظر لبقية اليوم» يتقدم على الكل.",
        "Priority: the app's explicit mode first (always allowed/blocked, while-open), then the active profile, then schedules. A block-for-today data limit outranks everything."),12,MUT,false);
      prio.setPadding(0,dp(14),0,0);c.addView(prio);
      bottomSheet(T("الملفات والجدولة","Profiles & schedule"),c);
    });
  }
  void profileAppsSheet(final String pid){
    safeRun(T("تطبيقات الملف","profile apps"),()->{
      if(!appsLoaded){toast(T("التطبيقات ما زالت تُحمّل، جرّب بعد لحظة.","Apps are still loading; try in a moment."));return;}
      LinearLayout c=col();
      c.addView(tv(T("فعّل التطبيق لينتمي إلى ملف "+Store.profileName(pid,true)+". إن كان وضعه «مسموح دائمًا» سنحوّله إلى «حسب الجدول» ليعمل الملف عليه.",
        "Turn an app on to put it in the "+Store.profileName(pid,false)+" profile. If it was Always allowed we switch it to Scheduled so the profile can act on it."),13,MUT,false));
      final EditText search=new EditText(this);
      search.setHint(T("ابحث عن تطبيق…","Search apps…"));
      search.setTextColor(TX);search.setHintTextColor(MUT);search.setSingleLine(true);
      search.setBackground(round(CARD,LINE,14));search.setPadding(dp(14),dp(10),dp(14),dp(10));
      LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(-1,-2);
      slp.setMargins(0,dp(10),0,dp(6));search.setLayoutParams(slp);
      c.addView(search);
      final LinearLayout listHost=col();c.addView(listHost);
      final Runnable[] render=new Runnable[1];
      render[0]=()->{
        listHost.removeAllViews();
        String q=Logic.normalizeSearch(search.getText().toString());
        Map<String,RuleLogic.AppRule> rules=Store.rules(this);
        int shown=0;
        for(final Logic.AppItem app:apps){
          if(app.system&&!rules.containsKey(app.pkg))continue;
          if(!q.isEmpty()&&!Logic.normalizeSearch(app.label+" "+app.pkg).contains(q))continue;
          if(++shown>120)break;
          RuleLogic.AppRule r=rules.get(app.pkg);
          boolean member=r!=null&&r.inProfile(pid);
          LinearLayout rowL=row();rowL.setPadding(0,dp(7),0,dp(7));rowL.setClickable(true);
          ImageView iv=new ImageView(this);loadIconAsync(iv,app.pkg);
          rowL.addView(iv,new LinearLayout.LayoutParams(dp(36),dp(36)));
          LinearLayout mid=col();mid.setPadding(dp(10),0,dp(8),0);
          TextView nm=tv(app.label,14,TX,true);nm.setSingleLine(true);
          nm.setEllipsize(TextUtils.TruncateAt.END);mid.addView(nm);
          mid.addView(tv(Store.modeName(app.mode,ar),11,MUT,false));
          rowL.addView(mid,new LinearLayout.LayoutParams(0,-2,1));
          final ToggleView t=new ToggleView(member);rowL.addView(t);
          rowL.setOnClickListener(v->safeRun(T("الملف","profile"),()->{
            t.setOn(!t.on);
            RuleLogic.AppRule rule=Store.rule(this,app.pkg);
            rule.setProfile(pid,t.on);
            if(t.on&&"allow".equals(rule.mode))rule.mode="schedule";
            Store.saveRule(this,rule);
            app.mode=rule.mode;app.blocked=!rule.mode.equals("allow");
            refreshEngine();refreshData();refreshHomeLive();
          }));
          listHost.addView(rowL);
        }
        if(shown==0)listHost.addView(tv(T("لا نتائج لبحثك.","No results for your search."),13,MUT,false));
      };
      search.addTextChangedListener(new TextWatcher(){
        public void beforeTextChanged(CharSequence s,int a,int b,int d){}
        public void onTextChanged(CharSequence s,int a,int b,int d){render[0].run();}
        public void afterTextChanged(Editable e){}});
      render[0].run();
      bottomSheet(T("تطبيقات ملف "+Store.profileName(pid,true),
                    Store.profileName(pid,false)+" profile apps"),c);
    });
  }
  // ---- Permissions report ----
  Map<String,List<String[]>> permData=null;
  String permGroupName(String g){
    switch(g){
      case "camera":return T("الكاميرا","Camera");
      case "mic":return T("المايكروفون","Microphone");
      case "location":return T("الموقع","Location");
      case "contacts":return T("جهات الاتصال","Contacts");
      case "photos":return T("الصور والملفات","Photos & files");
      case "sms":return T("الرسائل SMS","SMS messages");
      case "phone":return T("الهاتف والمكالمات","Phone & calls");
      default:return g;
    }
  }
  String permGroupGlyph(String g){
    switch(g){
      case "camera":return "camera";case "mic":return "mic";case "location":return "pin";
      case "contacts":return "contacts";case "photos":return "photos";case "sms":return "sms";
      case "phone":return "call";default:return "shield";
    }
  }
  void openPermissionsReport(){
    safeRun(T("تقرير الصلاحيات","permissions report"),()->{
      closePermissionsReport();
      LinearLayout overlay=col();overlay.setBackgroundColor(BG);
      LinearLayout top=row();top.setPadding(dp(12),dp(10),dp(12),dp(6));
      Button back=btn(T("› رجوع","‹ Back"),CARD,TX);
      back.setOnClickListener(v->closePermissionsReport());
      top.addView(back);
      LinearLayout tm=col();tm.setPadding(dp(12),0,0,0);
      tm.addView(tv(T("تقرير الصلاحيات","Permissions report"),21,TX,true));
      tm.addView(tv(T("من عنده ماذا، من منح هاتفك الفعلي — اضغط تطبيقًا لفتح صلاحياته في النظام",
        "Who has what, from your phone's actual grants — tap an app to open its system permissions"),12,MUT,false));
      top.addView(tm,new LinearLayout.LayoutParams(0,-2,1));
      overlay.addView(top);
      LinearLayout page=col();page.setPadding(dp(14),dp(4),dp(14),dp(20));
      final EditText search=new EditText(this);
      search.setHint(T("ابحث عن تطبيق…","Search apps…"));
      search.setTextColor(TX);search.setHintTextColor(MUT);search.setSingleLine(true);
      search.setBackground(round(CARD,LINE,14));search.setPadding(dp(14),dp(10),dp(14),dp(10));
      page.addView(search);
      final LinearLayout listHost=col();page.addView(listHost);
      listHost.addView(tv(T("جارٍ فحص صلاحيات تطبيقاتك…","Checking your apps' permissions…"),13,MUT,false));
      search.addTextChangedListener(new TextWatcher(){
        public void beforeTextChanged(CharSequence s,int a,int b,int d){}
        public void onTextChanged(CharSequence s,int a,int b,int d){
          permQuery=s==null?"":s.toString();renderPermissions(listHost);}
        public void afterTextChanged(Editable e){}});
      overlay.addView(scroll(page),new LinearLayout.LayoutParams(-1,0,1));
      root.addView(overlay,new FrameLayout.LayoutParams(-1,-1));
      permOverlay=overlay;
      bg.execute(()->{
        Map<String,List<String[]>> data=new LinkedHashMap<>();
        for(String g:RuleLogic.PERM_GROUPS)data.put(g,new ArrayList<>());
        try{
          PackageManager pm=getPackageManager();
          for(PackageInfo pi:pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)){
            if(pi.packageName.equals(getPackageName()))continue;
            if(pi.requestedPermissions==null)continue;
            Set<String> groups=new HashSet<>();
            for(int i=0;i<pi.requestedPermissions.length;i++){
              String g=RuleLogic.permissionGroup(pi.requestedPermissions[i]);
              if(g==null)continue;
              boolean granted=pi.requestedPermissionsFlags!=null
                &&i<pi.requestedPermissionsFlags.length
                &&(pi.requestedPermissionsFlags[i]
                   &PackageInfo.REQUESTED_PERMISSION_GRANTED)!=0;
              if(granted)groups.add(g);
            }
            if(groups.isEmpty())continue;
            String label=pi.applicationInfo!=null
              ?String.valueOf(pm.getApplicationLabel(pi.applicationInfo)):pi.packageName;
            for(String g:groups)data.get(g).add(new String[]{pi.packageName,label});
          }
          for(List<String[]> l:data.values())
            Collections.sort(l,(a,b)->a[1].compareToIgnoreCase(b[1]));
        }catch(Throwable ignored){}
        ui.post(()->{permData=data;renderPermissions(listHost);});
      });
    });
  }
  void renderPermissions(LinearLayout listHost){
    if(listHost==null||permData==null)return;
    safeRun(T("تقرير الصلاحيات","permissions report"),()->{
      listHost.removeAllViews();
      String q=Logic.normalizeSearch(permQuery);
      for(final String g:RuleLogic.PERM_GROUPS){
        List<String[]> all=permData.get(g);
        List<String[]> shown=new ArrayList<>();
        for(String[] e:all)
          if(q.isEmpty()||Logic.normalizeSearch(e[1]+" "+e[0]).contains(q))shown.add(e);
        boolean expanded=permExpanded.contains(g)||!q.isEmpty();
        LinearLayout head=row();head.setClickable(true);pressScale(head);
        head.setBackground(ripple(grad(CARD2,CARD,LINE,16),16));
        head.setPadding(dp(10),dp(8),dp(10),dp(8));
        head.addView(iconChipKind(permGroupGlyph(g),CY,38));
        head.addView(tv("  "+permGroupName(g)+" ("+shown.size()+")",15,TX,true),
          new LinearLayout.LayoutParams(0,-2,1));
        head.addView(tv(expanded?"▾":"▸",15,MUT,true));
        LinearLayout.LayoutParams hlp=new LinearLayout.LayoutParams(-1,-2);
        hlp.setMargins(0,dp(10),0,dp(4));head.setLayoutParams(hlp);
        head.setOnClickListener(v->{
          if(permExpanded.contains(g))permExpanded.remove(g);else permExpanded.add(g);
          renderPermissions(listHost);});
        listHost.addView(head);
        if(!expanded)continue;
        if(shown.isEmpty()){
          listHost.addView(tv(T("لا تطبيق عنده هذه الصلاحية.","No app has this permission."),13,MUT,false));
          continue;
        }
        for(final String[] e:shown){
          LinearLayout rowL=row();rowL.setPadding(dp(6),dp(7),dp(6),dp(7));
          rowL.setClickable(true);pressScale(rowL);
          rowL.setBackground(ripple(grad(CARD2,CARD,LINE,16),16));
          ImageView iv=new ImageView(this);loadIconAsync(iv,e[0]);
          rowL.addView(iv,new LinearLayout.LayoutParams(dp(36),dp(36)));
          TextView nm=tv("  "+e[1],14,TX,false);nm.setSingleLine(true);
          nm.setEllipsize(TextUtils.TruncateAt.END);
          rowL.addView(nm,new LinearLayout.LayoutParams(0,-2,1));
          rowL.addView(tv(T("صلاحياته ‹","Permissions ›"),12,CY,true));
          rowL.setOnClickListener(v->openAppPermissions(e[0],e[1]));
          LinearLayout.LayoutParams rlp=new LinearLayout.LayoutParams(-1,-2);
          rlp.setMargins(0,dp(3),0,dp(3));rowL.setLayoutParams(rlp);
          listHost.addView(rowL);
        }
      }
    });
  }
  void openAppPermissions(String pkg,String label){
    safeRun(T("صلاحيات التطبيق","app permissions"),()->{
      Intent i=new Intent("android.intent.action.MANAGE_APP_PERMISSIONS");
      i.putExtra("android.intent.extra.PACKAGE_NAME",pkg);
      if(getPackageManager().resolveActivity(i,0)!=null){startActivity(i);return;}
      Intent d=new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:"+pkg));
      startActivity(d);
      showBanner(T("فتحنا صفحة "+label+" في النظام؛ صلاحياته داخلها.",
                   "Opened "+label+" in system settings; its permissions are inside."),2,null);
    });
  }
  void closePermissionsReport(){
    if(permOverlay!=null&&permOverlay.getParent() instanceof ViewGroup)
      ((ViewGroup)permOverlay.getParent()).removeView(permOverlay);
    permOverlay=null;
  }
  // ---- Backup & restore ----
  void backupSheet(){
    LinearLayout c=col();
    c.addView(tv(T("ملف واحد يحفظ إعدادات كل تطبيق وملفاتك ومفضلتك ومظهر التطبيق واسم خلفيته. لا مفاتيح ولا أسرار ولا صورتك الشخصية فيه، وتختار مكانه بنفسك.",
      "One file with every app's settings, your profiles, favourites, appearance and background name. No keys, secrets or personal photo in it, and you choose where it goes."),13,MUT,false));
    Button exp=btn(T("تصدير نسخة احتياطية","Export a backup"),GN,0xFF06281A);
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
    lp.setMargins(0,dp(14),0,dp(6));exp.setLayoutParams(lp);
    final Dialog[] holder=new Dialog[1];
    exp.setOnClickListener(v->{holder[0].dismiss();
      try{
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE,"myphone-backup.json");
        startActivityForResult(i,51);
      }catch(Exception e){toast(T("ما قدرنا نفتح منتقي الملفات الآن.","We could not open the file picker just now."));}});
    c.addView(exp);
    Button imp=btn(T("استيراد نسخة احتياطية","Import a backup"),CARD,CY);
    imp.setOnClickListener(v->{holder[0].dismiss();
      try{
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i,52);
      }catch(Exception e){toast(T("ما قدرنا نفتح منتقي الملفات الآن.","We could not open the file picker just now."));}});
    c.addView(imp);
    holder[0]=bottomSheet(T("النسخ الاحتياطي والاستعادة","Backup & restore"),c);
  }
  RuleLogic.Backup currentBackup(){
    RuleLogic.Backup bk=new RuleLogic.Backup();
    bk.rules.putAll(Store.rules(this));
    bk.profiles.putAll(Store.profiles(this));
    bk.favs.addAll(sysFavs());
    bk.recent.addAll(sysRecent());
    bk.settings.put("lang",prefs.getString("lang","ar"));
    bk.settings.put("theme",prefs.getString("theme","system"));
    bk.settings.put("font",prefs.getString("font","normal"));
    bk.settings.put("bg_choice",Logic.bgBackupValue(bgChoice()));
    bk.settings.put("bg_dim",String.valueOf(prefs.getInt("bg_dim",45)));
    bk.settings.put("bg_blur",String.valueOf(prefs.getInt("bg_blur",35)));
    bk.settings.put("active_profile",prefs.getString("active_profile",""));
    bk.settings.put("global_sched",String.valueOf(prefs.getBoolean("global_sched",false)));
    bk.settings.put("global_days",String.valueOf(prefs.getInt("global_days",127)));
    bk.settings.put("global_start",String.valueOf(prefs.getInt("global_start",1320)));
    bk.settings.put("global_end",String.valueOf(prefs.getInt("global_end",420)));
    return bk;
  }
  void writeBackup(final Uri uri){
    bg.execute(()->{
      String msg;boolean ok=true;
      try{
        String json=RuleLogic.buildBackup(currentBackup());
        OutputStream out=getContentResolver().openOutputStream(uri,"wt");
        out.write(json.getBytes("UTF-8"));out.flush();out.close();
        msg=T("حُفظت النسخة الاحتياطية: "+Store.rules(this).size()+" تطبيقًا له إعدادات.",
              "Backup saved: "+Store.rules(this).size()+" apps with settings.");
      }catch(Exception e){ok=false;
        msg=T("ما قدرنا نكتب الملف. جرّب مكانًا آخر.","We could not write the file. Try another place.");}
      final String m=msg;final boolean fok=ok;
      ui.post(()->showBanner(m,fok?0:1,null));
    });
  }
  void readBackup(final Uri uri){
    bg.execute(()->{
      RuleLogic.Backup bk=null;String err=null;
      try{
        InputStream in=getContentResolver().openInputStream(uri);
        ByteArrayOutputStream bos=new ByteArrayOutputStream();
        byte[] buf=new byte[8192];int n;
        while((n=in.read(buf))>0){
          bos.write(buf,0,n);
          if(bos.size()>2*1024*1024)throw new IllegalArgumentException("too big");
        }
        in.close();
        bk=RuleLogic.parseBackup(new String(bos.toByteArray(),"UTF-8"));
      }catch(Exception e){err=errDetails(e);}
      final RuleLogic.Backup fbk=bk;final String ferr=err;
      ui.post(()->{
        if(fbk==null){
          showBanner(T("هذا الملف لا يبدو نسخة My Phone الاحتياطية. لم يتغير شيء.",
                       "This file does not look like a My Phone backup. Nothing changed."),1,ferr);
          return;
        }
        LinearLayout c=col();
        c.addView(tv(T("في هذه النسخة: "+fbk.rules.size()+" تطبيقًا له إعدادات، و"
          +fbk.profiles.size()+" ملفات، و"+fbk.favs.size()+" مفضلة. الاستيراد يستبدل إعداداتك الحالية بها.",
          "This backup has "+fbk.rules.size()+" apps with settings, "
          +fbk.profiles.size()+" profiles and "+fbk.favs.size()
          +" favourites. Importing replaces your current settings with it."),14,TX,false));
        final Dialog[] holder=new Dialog[1];
        Button yes=btn(T("نعم، استوردها","Yes, import it"),GN,0xFF06281A);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.setMargins(0,dp(14),0,dp(6));yes.setLayoutParams(lp);
        yes.setOnClickListener(v->{holder[0].dismiss();applyBackup(fbk);});
        c.addView(yes);
        Button no=btn(T("لا، رجوع","No, go back"),CARD,TX);
        no.setOnClickListener(v->holder[0].dismiss());
        c.addView(no);
        holder[0]=bottomSheet(T("معاينة النسخة الاحتياطية","Backup preview"),c);
      });
    });
  }
  void applyBackup(RuleLogic.Backup bk){
    safeRun(T("الاستيراد","import"),()->{
      Store.saveRules(this,bk.rules);
      if(!bk.profiles.isEmpty())Store.saveProfiles(this,bk.profiles);
      SharedPreferences.Editor ed=prefs.edit();
      ed.putStringSet("sys_favs",new HashSet<>(bk.favs));
      ed.putString("sys_recent",Logic.joinIdList(bk.recent));
      boolean recreate=false;
      for(Map.Entry<String,String> e:bk.settings.entrySet()){
        String k=e.getKey(),v=e.getValue();
        if(k.equals("lang")||k.equals("theme")||k.equals("font")){
          if(!v.equals(prefs.getString(k,"")))recreate=true;
          ed.putString(k,v);
        }else if(k.equals("bg_choice")){
          String choice=Logic.validBgChoice(v);
          // The backup carries the name only, never the personal photo.
          if(choice.equals("photo")&&!bgPhotoFile().exists())choice="default";
          ed.putString(k,choice);
        }else if(k.equals("bg_dim")||k.equals("bg_blur")){
          try{ed.putInt(k,Logic.clampPercent(Integer.parseInt(v)));}catch(Exception ignored){}
        }else if(k.equals("active_profile")){
          if(v.equals("study")||v.equals("work")||v.equals("sleep")||v.isEmpty())
            ed.putString(k,v);
        }
        else if(k.equals("global_sched"))ed.putBoolean(k,Boolean.parseBoolean(v));
        else if(k.equals("global_days")){
          try{ed.putInt(k,Integer.parseInt(v)&127);}catch(Exception ignored){}
        }else if(k.equals("global_start")||k.equals("global_end")){
          try{ed.putInt(k,Math.max(0,Math.min(1439,Integer.parseInt(v))));}
          catch(Exception ignored){}
        }
      }
      ed.apply();
      loadAppsAsync();refreshEngine();applyBackground(true);
      showBanner(T("استُوردت النسخة الاحتياطية وطُبّقت إعداداتها.",
                   "Backup imported and its settings applied."),0,null);
      if(recreate)ui.postDelayed(()->{
        ar=!"en".equals(prefs.getString("lang","ar"));
        getWindow().getDecorView().setLayoutDirection(
          ar?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
        rebuildUiInstant();},600);
      else{refreshHomeLive();if(tab==1)refreshData();if(tab==2)renderSystemList(true);}
    });
  }
  // ---- Appearance, background & font ----
  View bgSwatch(final String id){
    LinearLayout wrap=col();wrap.setGravity(Gravity.CENTER_HORIZONTAL);
    wrap.setClickable(true);pressScale(wrap);
    FrameLayout sw=new FrameLayout(this);
    if(id.equals("photo")){
      sw.setBackground(round(CHIP_BG,CY,14));
      IconView iv=new IconView("photos",CY);
      sw.addView(iv,new FrameLayout.LayoutParams(dp(26),dp(26),Gravity.CENTER));
    }else if(id.equals("default")){
      sw.setBackground(grad(HERO1,HERO2,LINE,14));
    }else{
      GradientDrawable g=new GradientDrawable(
        GradientDrawable.Orientation.TL_BR,bgGradient(id));
      g.setCornerRadius(dp(14));g.setStroke(dp(1),LINE);
      sw.setBackground(g);
    }
    boolean selected=id.equals(bgChoice());
    if(selected){
      FrameLayout ring=new FrameLayout(this);
      ring.setBackground(round(Color.TRANSPARENT,GN,14));
      sw.addView(ring,new FrameLayout.LayoutParams(-1,-1));
      IconView ck=new IconView("check",GN);ck.filled=true;
      FrameLayout.LayoutParams ckp=new FrameLayout.LayoutParams(dp(20),dp(20),
        Gravity.TOP|Gravity.END);
      ckp.setMargins(0,dp(2),dp(2),0);sw.addView(ck,ckp);
    }
    wrap.addView(sw,new LinearLayout.LayoutParams(-1,dp(52)));
    TextView lab=tv(bgName(id),11.5f,selected?GN:TX,selected);
    lab.setGravity(Gravity.CENTER);lab.setPadding(0,dp(4),0,0);
    wrap.addView(lab);
    wrap.setContentDescription(bgName(id));
    wrap.setOnClickListener(v->{
      if(id.equals("photo")&&!bgPhotoFile().exists()){pickBgPhoto();return;}
      setBgChoice(id);
      showBanner(T("أصبحت الخلفية: ","Background is now: ")+bgName(id),0,null);
      if(appearanceDialog!=null&&appearanceDialog.isShowing()){
        appearanceDialog.dismiss();appearanceSheet();}
    });
    return wrap;
  }
  View sliderRow(String title,int value,final java.util.function.Consumer<Integer> cb){
    LinearLayout wrap=col();wrap.setPadding(0,dp(10),0,0);
    LinearLayout r=row();
    TextView slab=tv(title,14,TX,true);slab.setMinWidth(dp(96));
    r.addView(slab,new LinearLayout.LayoutParams(0,-2,1));
    final TextView val=tv(value+"%",13,CY,true);r.addView(val);
    wrap.addView(r);
    SeekBar bar=new SeekBar(this);
    bar.setMax(100);bar.setProgress(Logic.clampPercent(value));
    bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
      public void onProgressChanged(SeekBar b,int prog,boolean fromUser){
        val.setText(prog+"%");if(fromUser)cb.accept(prog);}
      public void onStartTrackingTouch(SeekBar b){}
      public void onStopTrackingTouch(SeekBar b){}
    });
    wrap.addView(bar);
    return wrap;
  }
  Dialog appearanceDialog=null;
  void appearanceSheet(){
    LinearLayout c=col();
    c.addView(choiceRow(T("المظهر","Appearance"),
      new String[]{T("حسب النظام","System"),T("فاتح","Light"),T("داكن","Dark")},
      new String[]{"system","light","dark"},prefs.getString("theme","system"),
      v->{prefs.edit().putString("theme",v).apply();
          if(appearanceDialog!=null)appearanceDialog.dismiss();
          rebuildUiInstant();appearanceSheet();}));
    c.addView(choiceRow(T("حجم الخط","Font size"),
      new String[]{T("صغير","Small"),T("عادي","Normal"),T("كبير","Large")},
      new String[]{"small","normal","large"},prefs.getString("font","normal"),
      v->{prefs.edit().putString("font",v).apply();
          if(appearanceDialog!=null)appearanceDialog.dismiss();
          rebuildUiInstant();appearanceSheet();}));
    TextView bgTitle=tv(T("خلفية التطبيق","App background"),15,TX,true);
    bgTitle.setPadding(0,dp(16),0,dp(8));c.addView(bgTitle);
    String[] ids=Logic.BG_CHOICES;
    for(int r=0;r<ids.length;r+=4){
      LinearLayout rowL=row();
      for(int i=r;i<Math.min(ids.length,r+4);i++){
        View sw=bgSwatch(ids[i]);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
        lp.setMargins(dp(4),dp(4),dp(4),dp(4));sw.setLayoutParams(lp);
        rowL.addView(sw);
      }
      c.addView(rowL);
    }
    LinearLayout btns=row();btns.setPadding(0,dp(8),0,0);
    Button photo=btn(T("صورة من معرضي","Photo from my gallery"),CARD,CY);
    photo.setOnClickListener(v->pickBgPhoto());
    Button wall=btn(T("خلفية هاتفي الحالية","My phone wallpaper"),CARD,PU);
    wall.setOnClickListener(v->usePhoneWallpaper());
    for(Button b:new Button[]{photo,wall}){
      b.setTextSize(12.5f);
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
      lp.setMargins(dp(3),0,dp(3),0);b.setLayoutParams(lp);btns.addView(b);
    }
    c.addView(btns);
    c.addView(sliderRow(T("تعتيم الصورة لراحة القراءة","Photo dimming for readability"),
      prefs.getInt("bg_dim",45),
      v->{prefs.edit().putInt("bg_dim",v).apply();
          if(bgChoice().equals("photo"))applyBackground(false);}));
    c.addView(sliderRow(T("ضبابية الصورة","Photo blur"),
      prefs.getInt("bg_blur",35),
      v->{prefs.edit().putInt("bg_blur",v).apply();
          if(bgChoice().equals("photo"))loadBgPhotoAsync();}));
    c.addView(tv(T("تطبق الخلفية فورًا على كل الشاشات وتحفظ. النسخة الاحتياطية تحمل اسم الخلفية فقط، ولا تحمل صورتك الشخصية — عند الاستعادة على هاتف آخر اختر الصورة من جديد.",
      "The background applies at once on every screen and is kept. A backup carries only the background name, never your personal photo — on another phone, pick the photo again after restoring."),12,MUT,false));
    appearanceDialog=bottomSheet(T("المظهر والخلفية وحجم الخط","Appearance, background & font"),c);
  }

}
