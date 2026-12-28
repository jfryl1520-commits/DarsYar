# Room and library backups persist the enum names. Keep them stable across builds.
-keep enum ir.darsyar.domain.Kind { *; }

# Existing scheduled reminders reference this exact worker name.
-keep class ir.darsyar.Reminder extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class ir.darsyar.StudyVM { public <init>(android.app.Application); }
-dontwarn org.bouncycastle.**
-dontwarn com.gemalto.jp2.JP2Decoder
