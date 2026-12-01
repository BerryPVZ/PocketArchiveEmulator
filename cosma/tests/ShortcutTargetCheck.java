package org.touchhle.android;
import java.io.*;
import java.nio.file.*;
public final class ShortcutTargetCheck {
 static void rejects(File root,String name)throws Exception {try{PocketShortcutTarget.resolve(root,name);throw new AssertionError("Accepted "+name);}catch(IOException expected){}}
 public static void main(String[] args)throws Exception {
  Path base=Files.createTempDirectory("ipa-shortcut-check"),library=Files.createDirectory(base.resolve("apps"));
  String name="Café 植物 #1.IPA";Path app=Files.write(library.resolve(name),new byte[]{1});
  if(!PocketShortcutTarget.resolve(library.toFile(),name).equals(app.toFile().getCanonicalFile()))throw new AssertionError("Unicode filename lost");
  Path outside=Files.write(base.resolve("outside.ipa"),new byte[]{1});Files.createSymbolicLink(library.resolve("escape.ipa"),outside);
  for(String bad:new String[]{null,"","../outside.ipa","/outside.ipa","x\\outside.ipa","x\0.ipa","outside.apk","escape.ipa","missing.ipa"})rejects(library.toFile(),bad);
  Files.delete(app);rejects(library.toFile(),name);
  System.out.println("Shortcut target checks passed: Unicode, case, removed IPA, traversal, non-IPA and symlink escape.");
 }
}
