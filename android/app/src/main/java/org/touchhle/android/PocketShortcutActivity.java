/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;
import java.io.IOException;
/** Tiny exported launcher bridge. Engine/options are resolved at tap time. */
public final class PocketShortcutActivity extends Activity {
    @Override public void onCreate(Bundle state){super.onCreate(state);
        try {
            Uri uri=getIntent().getData();
            if(uri==null||!"armpple".equals(uri.getScheme())||!"installed".equals(uri.getAuthority())
                    ||uri.getPathSegments().size()!=1||uri.getQuery()!=null||uri.getFragment()!=null)
                throw new IOException("Invalid app shortcut");
            PocketIpaLaunch.start(this,PocketShortcutTarget.resolve(CosmaFiles.directory(this),uri.getLastPathSegment()));
        }catch(Exception e){
            Toast.makeText(this,e.getMessage()==null?"Could not open app shortcut":e.getMessage(),Toast.LENGTH_LONG).show();
            startActivity(new Intent(this,CosmaActivity.class).putExtra("armpple.tab","library").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }finally{finish();}
    }
}
