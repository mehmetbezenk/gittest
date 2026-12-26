package com.mehmetbezenk.gununkelimesi;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Dilim alarmı, açılış, saat/saat dilimi/dil değişikliği ve güncelleme sonrası widget'ları yeniler. */
public class Refresher extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (LockNote.ACTION_DISMISSED.equals(intent.getAction())) {
            LockNote.post(ctx); // kaydırılıp silindiyse geri koy
            return;
        }
        WordWidget.updateAll(ctx);
    }
}
