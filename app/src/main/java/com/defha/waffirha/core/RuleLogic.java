package com.defha.waffirha.core;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

// Pure per-app rule logic: no Android deps, JVM-tested.
// Modes: allow (always), block (always), open (only while foreground),
// schedule (blocked in its window / global window / active profile).
// Priority, documented in-app: daily-limit block and the app's explicit
// mode first, then the active profile, then schedules. The Wi-Fi/mobile
// restriction is part of the app's own setting and applies whenever the
// app would otherwise be allowed.
public final class RuleLogic {
  public static final String[] PROFILE_IDS={"study","work","sleep"};

  public static final class AppRule{
    public String pkg,mode="allow",net="both",limitAction="notify",profiles="";
    public int graceMin=0,daysMask=127,startMin=22*60,endMin=7*60,limitMb=0;
    public boolean schedEnabled=false,notifyChange=false;
    public AppRule(String pkg){this.pkg=pkg;}
    public boolean isDefault(){
      return "allow".equals(mode)&&"both".equals(net)&&!schedEnabled&&limitMb<=0
        &&(profiles==null||profiles.isEmpty())&&!notifyChange&&graceMin==0;
    }
    public boolean inProfile(String id){
      if(profiles==null||id==null)return false;
      for(String p:profiles.split(","))if(p.trim().equals(id))return true;
      return false;
    }
    public void setProfile(String id,boolean on){
      TreeSet<String> s=new TreeSet<>();
      if(profiles!=null)for(String p:profiles.split(",")){String t=p.trim();if(!t.isEmpty())s.add(t);}
      if(on)s.add(id);else s.remove(id);
      StringBuilder b=new StringBuilder();
      for(String p:s){if(b.length()>0)b.append(',');b.append(p);}
      profiles=b.toString();
    }
    public String encode(){
      return pkg+"|"+mode+"|"+graceMin+"|"+net+"|"+(schedEnabled?1:0)+"|"+daysMask
        +"|"+startMin+"|"+endMin+"|"+limitMb+"|"+limitAction+"|"+(notifyChange?1:0)
        +"|"+(profiles==null?"":profiles);
    }
    public static AppRule decode(String line){
      if(line==null)return null;
      String[] f=line.split("\\|",-1);
      if(f.length<2||f[0].trim().isEmpty())return null;
      AppRule r=new AppRule(f[0].trim());
      r.mode=validMode(f[1]);
      if(f.length>2)r.graceMin=clampInt(parseInt(f[2],0),0,120);
      if(f.length>3)r.net=validNet(f[3]);
      if(f.length>4)r.schedEnabled="1".equals(f[4].trim());
      if(f.length>5)r.daysMask=parseInt(f[5],127)&127;
      if(f.length>6)r.startMin=clampInt(parseInt(f[6],1320),0,1439);
      if(f.length>7)r.endMin=clampInt(parseInt(f[7],420),0,1439);
      if(f.length>8)r.limitMb=clampInt(parseInt(f[8],0),0,1000000);
      if(f.length>9)r.limitAction="block".equals(f[9].trim())?"block":"notify";
      if(f.length>10)r.notifyChange="1".equals(f[10].trim());
      if(f.length>11)r.profiles=f[11].trim();
      return r;
    }
    public AppRule copy(){return decode(encode());}
  }
  public static String validMode(String m){
    if(m==null)return "allow";m=m.trim();
    return (m.equals("block")||m.equals("open")||m.equals("schedule"))?m:"allow";
  }
  public static String validNet(String n){
    if(n==null)return "both";n=n.trim();
    return (n.equals("wifi")||n.equals("mobile"))?n:"both";
  }
  static int parseInt(String s,int def){try{return Integer.parseInt(s.trim());}catch(Exception e){return def;}}
  static int clampInt(int v,int lo,int hi){return Math.max(lo,Math.min(hi,v));}

  public static final class Profile{
    public String id;public boolean autoEnabled=false;
    public int daysMask=127,startMin=9*60,endMin=17*60;
    public Profile(String id){this.id=id;
      if("sleep".equals(id)){startMin=23*60;endMin=7*60;}
      if("study".equals(id)){startMin=16*60;endMin=20*60;}
    }
    public String encode(){return id+"|"+(autoEnabled?1:0)+"|"+daysMask+"|"+startMin+"|"+endMin;}
    public static Profile decode(String line){
      if(line==null)return null;
      String[] f=line.split("\\|",-1);
      if(f.length<1||f[0].trim().isEmpty())return null;
      Profile p=new Profile(f[0].trim());
      if(f.length>1)p.autoEnabled="1".equals(f[1].trim());
      if(f.length>2)p.daysMask=parseInt(f[2],127)&127;
      if(f.length>3)p.startMin=clampInt(parseInt(f[3],p.startMin),0,1439);
      if(f.length>4)p.endMin=clampInt(parseInt(f[4],p.endMin),0,1439);
      return p;
    }
  }

  public static final class Ctx{
    public int dayOfWeek=2;          // Calendar: 1=Sunday .. 7=Saturday
    public int minuteOfDay=12*60;
    public long nowMs=0;
    public String foreground=null;   // package in front now, or null unknown
    public Map<String,Long> leftAt=new HashMap<>(); // pkg -> when it left foreground
    public String network="none";    // wifi | mobile | none | other
    public Set<String> activeProfiles=new HashSet<>();
    public long usageTodayBytes=-1;  // for the rule being decided
    public boolean globalSchedEnabled=false;
    public int globalDays=127,globalStart=22*60,globalEnd=7*60;
    public boolean usageAccess=true; // open-mode needs it; without, stays blocked
  }
  public static final class Decision{
    public final boolean blocked;public final String reason;
    Decision(boolean b,String r){blocked=b;reason=r;}
  }
  // daysMask bit0=Sunday .. bit6=Saturday (Calendar day-1).
  public static boolean dayOn(int daysMask,int calendarDay){
    if(calendarDay<1||calendarDay>7)return false;
    return (daysMask&(1<<(calendarDay-1)))!=0;
  }
  // Window [start,end) in minutes; start>end wraps past midnight and the
  // after-midnight part belongs to the previous day's mask entry.
  public static boolean inWindow(int daysMask,int calendarDay,int startMin,int endMin,int minute){
    if(startMin==endMin)return false;
    if(startMin<endMin)return dayOn(daysMask,calendarDay)&&minute>=startMin&&minute<endMin;
    if(minute>=startMin)return dayOn(daysMask,calendarDay);
    if(minute<endMin){int prev=calendarDay==1?7:calendarDay-1;return dayOn(daysMask,prev);}
    return false;
  }
  static boolean netBlocked(AppRule r,Ctx c){
    if("wifi".equals(r.net))return !"wifi".equals(c.network);
    if("mobile".equals(r.net))return !"mobile".equals(c.network);
    return false;
  }
  public static Decision decide(AppRule r,Ctx c){
    if(r==null)return new Decision(false,"default");
    if(c==null)c=new Ctx();
    // Daily limit with "block for the rest of today" wins over everything.
    if(r.limitMb>0&&"block".equals(r.limitAction)&&c.usageTodayBytes>=0
        &&c.usageTodayBytes>=(long)r.limitMb*1048576L)
      return new Decision(true,"limit");
    switch(validMode(r.mode)){
      case "block":return new Decision(true,"always");
      case "allow":
        return netBlocked(r,c)?new Decision(true,"network"):new Decision(false,"allowed");
      case "open":{
        if(!c.usageAccess)return new Decision(true,"needs-usage-access");
        boolean front=r.pkg.equals(c.foreground);
        if(!front&&r.graceMin>0){
          Long left=c.leftAt==null?null:c.leftAt.get(r.pkg);
          if(left!=null&&c.nowMs-left<=r.graceMin*60000L)front=true;
        }
        if(!front)return new Decision(true,"not-open");
        return netBlocked(r,c)?new Decision(true,"network"):new Decision(false,"open");
      }
      default:{ // schedule
        for(String pid:PROFILE_IDS)
          if(r.inProfile(pid)&&c.activeProfiles!=null&&c.activeProfiles.contains(pid))
            return new Decision(true,"profile:"+pid);
        if(r.schedEnabled&&inWindow(r.daysMask,c.dayOfWeek,r.startMin,r.endMin,c.minuteOfDay))
          return new Decision(true,"schedule");
        if(c.globalSchedEnabled&&inWindow(c.globalDays,c.dayOfWeek,c.globalStart,c.globalEnd,c.minuteOfDay))
          return new Decision(true,"global-schedule");
        return netBlocked(r,c)?new Decision(true,"network"):new Decision(false,"outside-schedule");
      }
    }
  }
  public static boolean limitReached(AppRule r,long usageTodayBytes){
    return r!=null&&r.limitMb>0&&usageTodayBytes>=0
      &&usageTodayBytes>=(long)r.limitMb*1048576L;
  }
  // Legacy v1.5 block list -> explicit block rules, nothing lost.
  public static Map<String,AppRule> migrateBlocked(Set<String> blocked){
    Map<String,AppRule> out=new TreeMap<>();
    if(blocked!=null)for(String p:blocked){
      if(p==null||p.trim().isEmpty())continue;
      AppRule r=new AppRule(p.trim());r.mode="block";out.put(r.pkg,r);
    }
    return out;
  }
  // Minutes from nowMinute until the next boundary in the list (1..1440).
  public static int minutesUntilNext(int nowMinute,Collection<Integer> boundaries){
    int best=1440;
    if(boundaries!=null)for(Integer b:boundaries){
      if(b==null)continue;
      int d=((b-nowMinute)%1440+1440)%1440;
      if(d==0)d=1440;
      if(d<best)best=d;
    }
    return best;
  }
  public static String fmtMinute(int minute){
    int m=((minute%1440)+1440)%1440;
    return String.format(Locale.US,"%02d:%02d",m/60,m%60);
  }
  // ---- Permission groups for the report (pure mapping) ----
  public static String permissionGroup(String perm){
    if(perm==null)return null;
    switch(perm){
      case "android.permission.CAMERA":return "camera";
      case "android.permission.RECORD_AUDIO":return "mic";
      case "android.permission.ACCESS_FINE_LOCATION":
      case "android.permission.ACCESS_COARSE_LOCATION":
      case "android.permission.ACCESS_BACKGROUND_LOCATION":return "location";
      case "android.permission.READ_CONTACTS":
      case "android.permission.WRITE_CONTACTS":return "contacts";
      case "android.permission.READ_MEDIA_IMAGES":
      case "android.permission.READ_MEDIA_VIDEO":
      case "android.permission.READ_EXTERNAL_STORAGE":
      case "android.permission.WRITE_EXTERNAL_STORAGE":
      case "android.permission.MANAGE_EXTERNAL_STORAGE":return "photos";
      case "android.permission.READ_SMS":
      case "android.permission.SEND_SMS":
      case "android.permission.RECEIVE_SMS":return "sms";
      case "android.permission.READ_PHONE_STATE":
      case "android.permission.CALL_PHONE":
      case "android.permission.READ_CALL_LOG":return "phone";
      default:return null;
    }
  }
  public static final String[] PERM_GROUPS={"camera","mic","location","contacts","photos","sms","phone"};
  // ---- Theme / font (pure) ----
  public static boolean resolveDark(String pref,boolean systemDark){
    if("light".equals(pref))return false;
    if("dark".equals(pref))return true;
    return systemDark; // "system" or unknown
  }
  public static float fontScale(String pref){
    if("small".equals(pref))return 0.9f;
    if("large".equals(pref))return 1.18f;
    return 1f;
  }
  // ---- Backup JSON (pure codec, no secrets) ----
  public static final class Backup{
    public Map<String,AppRule> rules=new TreeMap<>();
    public Map<String,Profile> profiles=new TreeMap<>();
    public Set<String> favs=new TreeSet<>();
    public List<String> recent=new ArrayList<>();
    public Map<String,String> settings=new TreeMap<>();
  }
  static String esc(String s){
    if(s==null)return "";
    StringBuilder b=new StringBuilder();
    for(char ch:s.toCharArray()){
      if(ch=='"')b.append("\\\"");
      else if(ch=='\\')b.append("\\\\");
      else if(ch=='\n')b.append("\\n");
      else if(ch=='\r')b.append("\\r");
      else if(ch=='\t')b.append("\\t");
      else if(ch<0x20)b.append(String.format(Locale.US,"\\u%04x",(int)ch));
      else b.append(ch);
    }
    return b.toString();
  }
  public static String buildBackup(Backup bk){
    StringBuilder b=new StringBuilder();
    b.append("{\"app\":\"My Phone\",\"version\":16,\"rules\":[");
    boolean first=true;
    for(AppRule r:bk.rules.values()){if(!first)b.append(',');first=false;
      b.append('"').append(esc(r.encode())).append('"');}
    b.append("],\"profiles\":[");first=true;
    for(Profile p:bk.profiles.values()){if(!first)b.append(',');first=false;
      b.append('"').append(esc(p.encode())).append('"');}
    b.append("],\"favs\":[");first=true;
    for(String f:bk.favs){if(!first)b.append(',');first=false;
      b.append('"').append(esc(f)).append('"');}
    b.append("],\"recent\":[");first=true;
    for(String f:bk.recent){if(!first)b.append(',');first=false;
      b.append('"').append(esc(f)).append('"');}
    b.append("],\"settings\":{");first=true;
    for(Map.Entry<String,String> e:bk.settings.entrySet()){if(!first)b.append(',');first=false;
      b.append('"').append(esc(e.getKey())).append("\":\"").append(esc(e.getValue())).append('"');}
    b.append("}}");
    // integrity: SHA-256 over the whole payload, verified on import
    // when present (older backups without it still import).
    String payload=b.toString();
    return payload.substring(0,payload.length()-1)
      +",\"checksum\":\""+sha256Hex(payload)+"\"}";
  }
  public static String sha256Hex(String text){
    try{
      byte[] h=MessageDigest.getInstance("SHA-256").digest(text.getBytes("UTF-8"));
      StringBuilder b=new StringBuilder();
      for(byte x:h)b.append(String.format(Locale.US,"%02x",x&0xff));
      return b.toString();
    }catch(Exception e){return "";}
  }
  static void verifyBackupChecksum(String json){
    if(json==null)return;
    String marker=",\"checksum\":\"";
    int at=json.lastIndexOf(marker);
    if(at<0)return; // pre-v1.8 backup: no checksum to verify
    int end=json.indexOf('"',at+marker.length());
    if(end<0)throw new IllegalArgumentException("checksum");
    String claimed=json.substring(at+marker.length(),end);
    String payload=json.substring(0,at)+"}";
    if(!sha256Hex(payload).equals(claimed))
      throw new IllegalArgumentException("checksum");
  }
  // Minimal JSON reader: objects, arrays, strings, numbers, booleans, null.
  static final class Json{
    final String s;int i;int depth=0;
    Json(String s){this.s=s==null?"":s;}
    void ws(){while(i<s.length()&&Character.isWhitespace(s.charAt(i)))i++;}
    Object parse(){ws();Object v=value();ws();return v;}
    Object value(){
      ws();if(i>=s.length())throw new IllegalArgumentException("empty");
      char c=s.charAt(i);
      if(c=='{'){if(++depth>32)throw new IllegalArgumentException("deep");
        i++;Map<String,Object> m=new LinkedHashMap<>();ws();
        if(i<s.length()&&s.charAt(i)=='}'){i++;depth--;return m;}
        while(true){ws();String k=string();ws();
          if(i>=s.length()||s.charAt(i)!=':')throw new IllegalArgumentException(":");
          i++;m.put(k,value());ws();
          if(i<s.length()&&s.charAt(i)==','){i++;continue;}
          if(i<s.length()&&s.charAt(i)=='}'){i++;depth--;return m;}
          throw new IllegalArgumentException("}");}}
      if(c=='['){if(++depth>32)throw new IllegalArgumentException("deep");
        i++;List<Object> l=new ArrayList<>();ws();
        if(i<s.length()&&s.charAt(i)==']'){i++;depth--;return l;}
        while(true){l.add(value());ws();
          if(i<s.length()&&s.charAt(i)==','){i++;continue;}
          if(i<s.length()&&s.charAt(i)==']'){i++;depth--;return l;}
          throw new IllegalArgumentException("]");}}
      if(c=='"')return string();
      if(s.startsWith("true",i)){i+=4;return Boolean.TRUE;}
      if(s.startsWith("false",i)){i+=5;return Boolean.FALSE;}
      if(s.startsWith("null",i)){i+=4;return null;}
      int st=i;
      while(i<s.length()&&"-+0123456789.eE".indexOf(s.charAt(i))>=0)i++;
      if(st==i)throw new IllegalArgumentException("value");
      return Double.parseDouble(s.substring(st,i));
    }
    String string(){
      if(i>=s.length()||s.charAt(i)!='"')throw new IllegalArgumentException("string");
      i++;StringBuilder b=new StringBuilder();
      while(i<s.length()){
        char c=s.charAt(i++);
        if(c=='"')return b.toString();
        if(c=='\\'&&i<s.length()){
          char e=s.charAt(i++);
          switch(e){
            case 'n':b.append('\n');break;case 'r':b.append('\r');break;
            case 't':b.append('\t');break;case 'b':b.append('\b');break;
            case 'f':b.append('\f');break;
            case 'u':if(i+4<=s.length()){b.append((char)Integer.parseInt(s.substring(i,i+4),16));i+=4;}break;
            default:b.append(e);
          }
        }else b.append(c);
      }
      throw new IllegalArgumentException("unterminated");
    }
  }
  @SuppressWarnings("unchecked")
  public static Backup parseBackup(String json){
    verifyBackupChecksum(json);
    Object root=new Json(json).parse();
    if(!(root instanceof Map))throw new IllegalArgumentException("not an object");
    Map<String,Object> m=(Map<String,Object>)root;
    if(!"My Phone".equals(m.get("app"))||!(m.get("version") instanceof Number))
      throw new IllegalArgumentException("not a My Phone backup");
    Backup bk=new Backup();
    Object rules=m.get("rules");
    if(rules instanceof List)for(Object o:(List<Object>)rules)
      if(o instanceof String){AppRule r=AppRule.decode((String)o);if(r!=null)bk.rules.put(r.pkg,r);}
    Object profs=m.get("profiles");
    if(profs instanceof List)for(Object o:(List<Object>)profs)
      if(o instanceof String){Profile p=Profile.decode((String)o);if(p!=null)bk.profiles.put(p.id,p);}
    Object favs=m.get("favs");
    if(favs instanceof List)for(Object o:(List<Object>)favs)
      if(o instanceof String)bk.favs.add((String)o);
    Object recent=m.get("recent");
    if(recent instanceof List)for(Object o:(List<Object>)recent)
      if(o instanceof String)bk.recent.add((String)o);
    Object settings=m.get("settings");
    if(settings instanceof Map)for(Map.Entry<String,Object> e:((Map<String,Object>)settings).entrySet())
      if(e.getValue()!=null)bk.settings.put(e.getKey(),String.valueOf(e.getValue()));
    return bk;
  }
}
