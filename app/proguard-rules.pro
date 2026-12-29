# Keep the CommonMark node tree and the extensions this app uses.
# Everything else (HTML/Markdown renderers included) is tree-shaken by R8.
-keep class org.commonmark.node.** { *; }
-keep class org.commonmark.ext.gfm.strikethrough.Strikethrough { *; }
-keep class org.commonmark.ext.gfm.strikethrough.StrikethroughExtension { *; }
-keep class org.commonmark.ext.gfm.tables.TableBlock { *; }
-keep class org.commonmark.ext.gfm.tables.TableBody { *; }
-keep class org.commonmark.ext.gfm.tables.TableCell { *; }
-keep class org.commonmark.ext.gfm.tables.TableHead { *; }
-keep class org.commonmark.ext.gfm.tables.TableRow { *; }
-keep class org.commonmark.ext.gfm.tables.TablesExtension { *; }
-keep class org.commonmark.ext.task.list.items.TaskListItemMarker { *; }
-keep class org.commonmark.ext.task.list.items.TaskListItemsExtension { *; }
-dontwarn org.commonmark.**

# Activities and the tile service are instantiated by Android from the
# manifest; the link model is kept with its members for the JSON mapping.
-keep class com.fynks.tools.MainActivity { *; }
-keep class com.fynks.tools.keyboard.PickerActivity { *; }
-keep class com.fynks.tools.keyboard.PickerTileService { *; }
-keep class com.fynks.tools.core.SavedLink { *; }
-keepclassmembers class com.fynks.tools.core.SavedLink { *; }

# Coil discovers some loaders reflectively; its consumer rules already cover
# the common cases, this only silences optional OkHttp references.
-dontwarn okhttp3.**
-dontwarn okio.**

# Smaller, tidier release artefacts.
-renamesourcefileattribute SourceFile
