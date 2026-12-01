Run from the project root with JDK 17:

```sh
javac -d /tmp/armpple-shortcut-tests android/app/src/main/java/org/touchhle/android/PocketShortcutTarget.java cosma/tests/ShortcutTargetCheck.java
java -cp /tmp/armpple-shortcut-tests org.touchhle.android.ShortcutTargetCheck
```

This covers file resolution only. Launcher pinning and actual guest execution need Android device testing.
