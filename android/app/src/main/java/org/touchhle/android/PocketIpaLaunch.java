/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import android.app.Activity;
import android.content.Intent;
import java.io.*;
/** Shared launch route for the library and pinned shortcuts; preferences stay live. */
final class PocketIpaLaunch {
    static void start(Activity activity,File app)throws IOException {
        File file=PocketShortcutTarget.resolve(CosmaFiles.directory(activity),app.getName());
        String engine=PocketLibrary.engine(activity,file);
        boolean reduced=activity.getSharedPreferences("cosma",0).getBoolean("reduced_motion",false);
        Intent intent=new Intent(activity,reduced?MainActivity.class:PocketLaunchActivity.class)
                .putExtra("cosma.ipa",file.getAbsolutePath())
                .putExtra("cosma.engine",engine)
                .putExtra("cosma.options",PocketOptionsUi.load(activity,file,engine));
        if(activity instanceof PocketShortcutActivity)intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        activity.startActivity(intent);PocketLibrary.launched(activity,file);
    }
}
