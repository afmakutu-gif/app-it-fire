package org.appitfire.fireops;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class ReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Notifier.post(c, i.getIntExtra("rc", 7), i.getStringExtra("t"), i.getStringExtra("x"));
    }
}
