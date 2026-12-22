/*
 * Copyright 2026 Yassine Safraoui.
 *
 * Based on Morphe Patches, https://github.com/MorpheApp/morphe-patches
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.yassine.patches.youtube.livecalendar

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.methodCall
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode

/**
 * In the class of the command router of an activity, which runs the commands of the buttons.
 */
private object CommandRouterFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    strings = listOf("com.google.android.apps.youtube.app.endpoint.routers.AccountScopeCommandRouterFragment")
)

internal object CommandRouterConstructorFingerprint : Fingerprint(
    classFingerprint = CommandRouterFingerprint,
    name = "<init>",
    parameters = listOf("Landroid/app/Activity;", "L", "Ljava/util/concurrent/Executor;"),
    filters = listOf(
        methodCall(smali = "Ljava/lang/Object;-><init>()V")
    )
)

/**
 * Runs one command with its context.
 */
internal object ExecuteCommandFingerprint : Fingerprint(
    classFingerprint = CommandRouterFingerprint,
    returnType = "V",
    parameters = listOf("L", "Ljava/util/Map;"),
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            definingClass = "this",
            parameters = listOf("L", "Ljava/util/Map;"),
            returnType = "V"
        )
    )
)
