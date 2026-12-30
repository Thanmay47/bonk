# WorkManager and Glance create these by name. Without their constructors, widgets never leave the loading state.
-keep class * extends androidx.work.InputMerger { <init>(); }
-keep class * extends androidx.work.ListenableWorker {
    <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }

# Glance stores which widget is which by class name. Names that change between builds would mix up widgets
# already on someone's home screen after an update.
-keep class * extends androidx.glance.appwidget.GlanceAppWidget
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver
