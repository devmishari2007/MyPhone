package com.defha.waffirha.system;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import com.defha.waffirha.data.Store;
import com.defha.waffirha.protection.BlockVpnService;
import com.defha.waffirha.protection.Guard;

// Fires at schedule/profile/limit boundaries: re-arm, refresh engine.
public class ScheduleReceiver extends BroadcastReceiver {
  @Override public void onReceive(Context c,Intent i){
    if(!Guard.ok(c))return;
    Store.scheduleNextAlarm(c);
    Store.ensureProtection(c);
    // If the engine is already running, nudge it to recompute now.
    if(BlockVpnService.running){
      try{c.startService(new Intent(c,BlockVpnService.class)
        .setAction(BlockVpnService.ACTION_REFRESH));}catch(Exception ignored){}
    }
    Store.refreshWidgets(c);
  }
}
