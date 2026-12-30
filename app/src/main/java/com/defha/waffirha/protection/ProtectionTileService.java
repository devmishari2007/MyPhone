package com.defha.waffirha.protection;

import android.app.PendingIntent;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.net.VpnService;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import com.defha.waffirha.R;
import com.defha.waffirha.data.Store;
import com.defha.waffirha.ui.MainActivity;
// Quick Settings tile: same toggle as the widget.
public class ProtectionTileService extends TileService {
  @Override public void onStartListening(){refresh();}
  @Override public void onClick(){
    if(!Guard.ok(this))return;
    if(BlockVpnService.running){
      Store.prefs(this).edit().putBoolean("protection",false).apply();
      try{stopService(new Intent(this,BlockVpnService.class));}catch(Exception ignored){}
    }else if(VpnService.prepare(this)!=null||!BlockVpnService.hasAnyRule(this)){
      Intent open=new Intent(this,MainActivity.class)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        .putExtra("start_protection",true);
      if(Build.VERSION.SDK_INT>=34){
        PendingIntent pi=PendingIntent.getActivity(this,9,open,
          PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        startActivityAndCollapse(pi);
      }else{
        startActivityAndCollapse(open);
      }
    }else{
      Store.prefs(this).edit().putBoolean("protection",true).apply();
      Intent i=new Intent(this,BlockVpnService.class)
        .setAction(BlockVpnService.ACTION_START);
      if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);
    }
    new Handler(Looper.getMainLooper()).postDelayed(this::refresh,700);
  }
  private void refresh(){
    try{
      Tile t=getQsTile();if(t==null)return;
      boolean ar=!"en".equals(Store.prefs(this).getString("lang","ar"));
      boolean on=BlockVpnService.running;
      t.setLabel("My Phone");
      if(Build.VERSION.SDK_INT>=29)
        t.setSubtitle(on?(ar?BlockVpnService.blockedNowCount+" بلا إنترنت"
                            :BlockVpnService.blockedNowCount+" offline")
                        :(ar?"متوقفة":"Off"));
      t.setState(on?Tile.STATE_ACTIVE:Tile.STATE_INACTIVE);
      t.setIcon(Icon.createWithResource(this,R.drawable.ic_tile));
      t.updateTile();
    }catch(Exception ignored){}
  }
}
