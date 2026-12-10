package com.neurotracee.autoswipe

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.security.MessageDigest

/**
 * 签名自检：判断「现在装着的这个包是谁签的」，以及「下回来的安装包能不能盖在当前这个包上」。
 *
 * 为什么需要它：安卓只认签名不认包名——同包名、不同签名，覆盖安装必然失败，
 * 系统只丢一句「应用未安装」，用户完全看不出原因。签名是唯一可靠的判断依据，
 * 而「谁装的」这种安装来源检测（F-Droid Basic、手动 adb、第三方商店）根本查不准。
 *
 * 判定规则：
 * - 指纹等于 [OFFICIAL_SHA256] → 官方签名版（从我们的 GitHub / Gitee 发布页装的）；
 * - 不等于 → 商店重签名版（F-Droid 用它自己的密钥编译签名）或来历不明的第三方重打包。
 */
object SignCheck {

    /**
     * 官方发布证书的 SHA-256（release keystore: autoswipe-release.jks，别名 autoswipe，
     * 证书 DN 为 CN=AutoSwipe, OU=Dev, O=Neurotracee, L=Datong, ST=Shanxi, C=CN）。
     *
     * 重新生成的办法（换 keystore 时必须同步改这里）：
     *   keytool -list -v -keystore autoswipe-release.jks -alias autoswipe
     * 取输出里的 SHA256 一行，去掉冒号、转大写。
     */
    const val OFFICIAL_SHA256 = "62846DB00B5D27190FCB9256A1FD9C370D213FAB3F51AA9282CA092B0AAA9E08"

    /** 当前安装包的签名指纹（大写十六进制）。读不出来返回 null */
    fun current(ctx: Context): String? = try {
        val pm = ctx.packageManager
        fingerprintsOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(ctx.packageName, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo?.let { si ->
                    (if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory)
                        ?.mapNotNull { it?.toByteArray() }
                }
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(ctx.packageName, PackageManager.GET_SIGNATURES)
                    .signatures?.mapNotNull { it?.toByteArray() }
            }
        )
    } catch (e: Exception) {
        null
    }

    /** 一个 APK 文件里的签名指纹。读不出来返回 null */
    @Suppress("DEPRECATION")
    fun ofApk(ctx: Context, apk: File): String? = try {
        val pm = ctx.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageArchiveInfo(apk.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            pm.getPackageArchiveInfo(apk.absolutePath, PackageManager.GET_SIGNATURES)
        }
        val certs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info?.signingInfo?.let { si ->
                (if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory)
                    ?.mapNotNull { it?.toByteArray() }
            }
        } else {
            info?.signatures?.mapNotNull { it?.toByteArray() }
        }
        fingerprintsOf(certs)
    } catch (e: Exception) {
        null
    }

    /** 现在装的是不是我们自己签名的那一版 */
    fun isOfficial(ctx: Context): Boolean =
        current(ctx).equals(OFFICIAL_SHA256, ignoreCase = true)

    /** 下回来的包能不能直接盖在当前安装上（同签名才能覆盖安装） */
    fun canOverwrite(ctx: Context, apk: File): Boolean {
        val mine = current(ctx) ?: return false
        val theirs = ofApk(ctx, apk) ?: return false
        return mine.equals(theirs, ignoreCase = true)
    }

    /** 只取一张证书的指纹：单签名取第一张，多签名拼接后一起算，保证结果稳定 */
    private fun fingerprintsOf(certs: List<ByteArray>?): String? {
        if (certs.isNullOrEmpty()) return null
        val md = MessageDigest.getInstance("SHA-256")
        if (certs.size == 1) return hex(md.digest(certs[0]))
        val per = certs.map { md.digest(it) }.sortedBy { hex(it) }
        md.reset()
        per.forEach { md.update(it) }
        return hex(md.digest())
    }

    private fun hex(b: ByteArray): String {
        val sb = StringBuilder(b.size * 2)
        for (x in b) {
            val v = x.toInt() and 0xFF
            sb.append("0123456789ABCDEF"[v ushr 4])
            sb.append("0123456789ABCDEF"[v and 0x0F])
        }
        return sb.toString()
    }

    /** 给界面看的短指纹：前 8 位 + … + 后 8 位 */
    fun short(sha: String?): String {
        val s = sha ?: return "—"
        return if (s.length <= 18) s else s.take(8) + "…" + s.takeLast(8)
    }
}
