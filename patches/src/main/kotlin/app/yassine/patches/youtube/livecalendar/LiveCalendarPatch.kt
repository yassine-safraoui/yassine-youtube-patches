/*
 * Copyright 2026 Yassine Safraoui.
 *
 * Based on Morphe Patches, https://github.com/MorpheApp/morphe-patches
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.yassine.patches.youtube.livecalendar

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceXml

private const val EXTENSION_CLASS = "Lapp/yassine/extension/youtube/livecalendar/LiveCalendar;"

private val CALENDAR_PERMISSIONS = listOf(
    "android.permission.READ_CALENDAR",
    "android.permission.WRITE_CALENDAR"
)

private val COMPATIBILITY_YOUTUBE = Compatibility(
    name = "YouTube",
    packageName = "com.google.android.youtube",
    apkFileType = ApkFileType.APK_REQUIRED,
    appIconColor = 0xFF0033,
    // Any version. Do not name one beside it, as Morphe Manager then only offers the patch for that version.
    targets = listOf(AppTarget(version = null))
)

@Suppress("unused")
val liveCalendarPatch = patch(
    name = "Live stream calendar",
    description = "Offers to add an upcoming live stream to the calendar when 'Notify me' is tapped, " +
            "and to remove it when the reminder is turned off. Adds the calendar permissions to the app.",
    default = true
) {
    compatibleWith(COMPATIBILITY_YOUTUBE)

    extendWith("extensions/yassine-youtube.mpe")

    execute {
        resourceXml("AndroidManifest.xml").use { manifest ->
            CALENDAR_PERMISSIONS.forEach { permission ->
                if (manifest.elements("uses-permission").none {
                        it.attribute("android:name") == permission
                    }
                ) {
                    manifest.root.appendChild("uses-permission") {
                        setAttribute("android:name", permission)
                    }
                }
            }
        }

        // Right after the super constructor, before the register of the activity can be reused.
        CommandRouterConstructorFingerprint.let {
            it.method.addInstruction(
                it.instructionMatches.first().index + 1,
                "invoke-static/range { p0 .. p1 }, " +
                        "$EXTENSION_CLASS->setActivity(Ljava/lang/Object;Landroid/app/Activity;)V"
            )
        }

        ExecuteCommandFingerprint.method.addInstruction(
            0,
            "invoke-static/range { p0 .. p1 }, " +
                    "$EXTENSION_CLASS->onCommand(Ljava/lang/Object;Lcom/google/protobuf/MessageLite;)V"
        )
    }
}
