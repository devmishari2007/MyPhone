package com.defha.waffirha.system;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import com.defha.waffirha.data.Store;
import com.defha.waffirha.protection.Guard;

// After reboot: re-arm schedule alarms and restart protection if the
// user had it on and VPN consent is still granted.
public class BootReceiver extends BroadcastReceiver {
  @Override public void onReceive(Context c,Intent i){
    if(!Guard.ok(c))return;
    String a=i==null?null:i.getAction();
    if(!Intent.ACTION_BOOT_COMPLETED.equals(a)
        &&!Intent.ACTION_MY_PACKAGE_REPLACED.equals(a))return;
    Store.scheduleNextAlarm(c);
    Store.ensureProtection(c);
    Store.refreshWidgets(c);
  }
}
