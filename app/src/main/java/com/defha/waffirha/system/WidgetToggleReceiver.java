package com.defha.waffirha.system;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import com.defha.waffirha.data.Store;
import com.defha.waffirha.protection.Guard;

// Widget tap target, exported=false: only our own PendingIntent can
// toggle protection; other apps cannot switch it off silently.
public class WidgetToggleReceiver extends BroadcastReceiver {
  @Override public void onReceive(Context c,Intent i){
    if(!Guard.ok(c))return;
    if(i!=null&&WidgetProvider.ACTION_TOGGLE.equals(i.getAction())){
      WidgetProvider.toggle(c);
      Store.refreshWidgets(c);
    }
  }
}
