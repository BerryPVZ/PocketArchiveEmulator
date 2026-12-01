package org.touchhle.android;
import java.util.*;
public final class EngineRoutingCheck {
 public static void main(String[] args) {
  if(new HashSet<>(Arrays.asList(CosmaEngines.IDS)).size()!=9)throw new AssertionError("duplicate/missing cores");
  String path="/apps/Café 植物.ipa";
  for(String engine:new String[]{"reborn","rebornexp"}) {
   String[] actual=PocketEngineOptions.arguments(path,engine,"trainer=on\ncomposition=on\npresent=readback\nvsync=off\nscale=2\nfixtext=on\nflex=on\n");
   List<String> a=Arrays.asList(actual);
   if(!a.get(0).equals(path)||!a.containsAll(Arrays.asList("--trainer","--force-composition","--present-mode=readback","--vsync=off","--scale-hack=2")))throw new AssertionError(engine+a);
   if(a.contains("--flex")||a.contains("--fix-text")!=engine.equals("reborn"))throw new AssertionError("unsupported option exposed "+engine+a);
   if(!CosmaEngines.valid(engine).equals(engine)||!CosmaEngines.library(engine).equals("touchHLE_"+engine))throw new AssertionError(engine);
   String[] rejected=PocketEngineOptions.arguments(path,engine,"vsync=invalid\nscale=999\ntrainer=--bogus\n");
   if(!Arrays.equals(rejected,new String[]{path}))throw new AssertionError("unvalidated options passed");
  }
  if(!CosmaEngines.library("berry").equals("touchHLE")||!CosmaEngines.library("klug").equals("touchHLE_klug"))throw new AssertionError("old mapping changed");
  System.out.println("9 core IDs; direct path/options and unsupported-value filtering verified for both Reborn cores.");
 }
}
