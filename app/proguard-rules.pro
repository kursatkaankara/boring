# Keep AndroidManifest-referenced components intact under R8
-keep public class com.kursatkaankara.boring.BoringApplication
-keep public class com.kursatkaankara.boring.ui.MainActivity
-keep public class com.kursatkaankara.boring.ui.SettingsActivity
-keep public class com.kursatkaankara.boring.service.UnlockMonitorService
-keep public class com.kursatkaankara.boring.service.BootReceiver
