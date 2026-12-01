/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import java.io.*;
import java.util.Locale;
/** A shortcut identifies an installed filename, never an arbitrary file path. */
final class PocketShortcutTarget {
    static File resolve(File directory,String name)throws IOException {
        if(name==null||name.isEmpty()||name.indexOf('/')>=0||name.indexOf('\\')>=0||name.indexOf('\0')>=0
                ||!name.toLowerCase(Locale.ROOT).endsWith(".ipa"))throw new IOException("Invalid app shortcut");
        File base=directory.getCanonicalFile(),file=new File(base,name).getCanonicalFile();
        if(!base.equals(file.getParentFile())||!file.isFile())throw new IOException("This IPA is no longer installed. Import it again from the library.");
        return file;
    }
}
