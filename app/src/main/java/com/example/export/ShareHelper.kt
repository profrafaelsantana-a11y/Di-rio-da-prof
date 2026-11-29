package com.example.export

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

data class ExportedFile(
    val file: File,
    val uri: Uri,
    val mimeType: String,
    val title: String,
)

object ShareHelper {
    const val MIME_PDF = "application/pdf"
    const val MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    fun getExportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun buildExportedFile(
        context: Context,
        file: File,
        mimeType: String,
        title: String,
    ): ExportedFile {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        return ExportedFile(file = file, uri = uri, mimeType = mimeType, title = title)
    }

    fun shareViaEmail(context: Context, exported: ExportedFile) {
        val emailIntent = Intent(Intent.ACTION_SEND).apply {
            type = exported.mimeType
            putExtra(Intent.EXTRA_SUBJECT, exported.title)
            putExtra(Intent.EXTRA_TEXT, "Segue em anexo o documento: ${exported.title}")
            putExtra(Intent.EXTRA_STREAM, exported.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        // Try to narrow to email apps via ACTION_SENDTO selector if available, otherwise standard chooser
        val mailtoCheck = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
        val emailHandlers = context.packageManager.queryIntentActivities(mailtoCheck, 0)
            .map { it.activityInfo.packageName }
            .toSet()

        if (emailHandlers.isNotEmpty()) {
            val resolvedSend = context.packageManager.queryIntentActivities(emailIntent, 0)
            val targetedIntents = resolvedSend
                .filter { it.activityInfo.packageName in emailHandlers }
                .map { info ->
                    Intent(emailIntent).apply {
                        setPackage(info.activityInfo.packageName)
                    }
                }
            if (targetedIntents.isNotEmpty()) {
                val chooser = Intent.createChooser(targetedIntents.first(), "Enviar por E-mail")
                if (targetedIntents.size > 1) {
                    chooser.putExtra(
                        Intent.EXTRA_INITIAL_INTENTS,
                        targetedIntents.drop(1).toTypedArray(),
                    )
                }
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(chooser)
                return
            }
        }
        val chooser = Intent.createChooser(emailIntent, "Enviar por E-mail").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun shareViaWhatsApp(context: Context, exported: ExportedFile) {
        val pm = context.packageManager
        val whatsappPkg = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
            try {
                pm.getPackageInfo(pkg, 0)
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
        }

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = exported.mimeType
            putExtra(Intent.EXTRA_STREAM, exported.uri)
            putExtra(Intent.EXTRA_TEXT, exported.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (whatsappPkg != null) {
                setPackage(whatsappPkg)
            }
        }

        if (whatsappPkg != null) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return
            } catch (_: Exception) {
                // Fallback to chooser below
            }
        }

        Toast.makeText(
            context,
            "WhatsApp não encontrado; abrindo opções de compartilhamento.",
            Toast.LENGTH_SHORT,
        ).show()
        shareGeneric(context, exported)
    }

    fun shareGeneric(context: Context, exported: ExportedFile) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = exported.mimeType
            putExtra(Intent.EXTRA_SUBJECT, exported.title)
            putExtra(Intent.EXTRA_STREAM, exported.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Compartilhar arquivo").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun openFile(context: Context, exported: ExportedFile) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(exported.uri, exported.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            shareGeneric(context, exported)
        }
    }
}
