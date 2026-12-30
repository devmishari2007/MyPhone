package com.defha.waffirha;
import com.defha.waffirha.core.Logic;
import android.app.Application;
import android.content.SharedPreferences;
import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

// Installs a crash catcher for the whole process (activity + VPN service).
// On an uncaught exception it synchronously saves a copyable report, then
// hands over to the previous default handler so Android behaves normally.
// MainActivity shows the saved report once on next launch (copy / dismiss).
public class MyPhoneApp extends Application {
  public static volatile String currentSection = "startup";
  public static final String PREFS = "waffirha";
  public static final String KEY_CRASH = "crash_report";

  @Override public void onCreate() {
    super.onCreate();
    final Thread.UncaughtExceptionHandler previous =
        Thread.getDefaultUncaughtExceptionHandler();
    Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
      try {
        String when = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
            .format(new Date());
        String report = Logic.crashReport(when,
            currentSection + " (thread=" + thread.getName() + ")",
            Logic.stackTraceString(error));
        SharedPreferences p = getSharedPreferences(PREFS, MODE_PRIVATE);
        p.edit().putString(KEY_CRASH, report).commit();
        try {
          File f = new File(getFilesDir(), "last_crash.txt");
          FileOutputStream out = new FileOutputStream(f);
          out.write(report.getBytes("UTF-8"));
          out.flush();
          out.close();
        } catch (Throwable ignored) { }
      } catch (Throwable ignored) {
        // Saving must never mask the original crash.
      }
      if (previous != null) {
        previous.uncaughtException(thread, error);
      } else {
        android.os.Process.killProcess(android.os.Process.myPid());
        System.exit(10);
      }
    });
  }
}
