package com.mdibrahim.mvideo;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

/** Takes the result of the PackageInstaller session, and opens Android's confirm screen when it asks. */
public class InstallReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent in) {
        if (in == null) return;
        int status = in.getIntExtra(PackageInstaller.EXTRA_STATUS, -1);
        String m = in.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm = in.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) {
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    c.startActivity(confirm);
                } catch (Exception ignored) {}
            }
        } else if (status == PackageInstaller.STATUS_SUCCESS) {
            Toast.makeText(c, "M Tube updated", Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(c, "Install did not finish" + (m == null ? "" : ": " + m),
                    Toast.LENGTH_LONG).show();
        }
    }
}
