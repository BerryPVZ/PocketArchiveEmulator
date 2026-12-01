/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import android.app.Activity;import android.content.Intent;import android.os.Bundle;
/** Opens the embedded ARMFlash frontend in its own process. */
public final class CheatArmflash extends Activity {
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        startActivity(new Intent().setClassName(this,"com.armsx.flashpoint.BootActivity"));
        finish();
    }
}
