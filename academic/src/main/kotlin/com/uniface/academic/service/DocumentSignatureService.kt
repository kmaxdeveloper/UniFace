package com.uniface.academic.service

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.SerializationFeature
import com.uniface.data.Role
import com.uniface.entity.academic.AcademicDocument
import com.uniface.entity.academic.ApprovalAction
import com.uniface.entity.academic.ApprovalRecord
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

@Service
class DocumentSignatureService(
    @Value("\${academic.signature.hmac-secret:UniFace_Neura_Academic_NonRepudiation_2026_Secret_Key}")
    private val hmacSecret: String
) {

    private val canonicalMapper: ObjectMapper = ObjectMapper()
        .configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true)

    companion object {
        const val GENESIS_HASH = "0000000000000000000000000000000000000000000000000000000000000000"
    }

    /**
     * Hujjat mazmunidan kanonik SHA-256 hash hisoblaydi.
     */
    fun computeContentHash(
        tenantId: String,
        documentType: String,
        title: String,
        version: Int,
        contentJson: String
    ): String {
        val normalizedJson = try {
            val tree = canonicalMapper.readTree(contentJson)
            canonicalMapper.writeValueAsString(tree)
        } catch (_: Exception) {
            contentJson.trim()
        }
        val payload = listOf(tenantId, documentType, title.trim(), version.toString(), normalizedJson)
            .joinToString("|")
        return sha256Hex(payload.toByteArray(StandardCharsets.UTF_8))
    }

    /**
     * Oldingi bosqich hash'iga zanjirlangan shaxsiy HMAC-SHA256 tasdiq hash'i (Non-repudiation).
     */
    fun computeApprovalHash(
        documentCode: String,
        documentVersion: Int,
        stepOrder: Int,
        action: ApprovalAction,
        actorUserId: Long,
        actorRole: Role,
        contentHash: String,
        previousApprovalHash: String,
        timestampUtc: Instant
    ): String {
        val payload = listOf(
            documentCode,
            documentVersion.toString(),
            stepOrder.toString(),
            action.name,
            actorUserId.toString(),
            actorRole.name,
            contentHash,
            previousApprovalHash,
            timestampUtc.toString()
        ).joinToString("|")
        return hmacSha256Hex(payload)
    }

    /**
     * Hujjat va barcha tasdiqlash yozuvlari zanjirining kriptografik yaxlitligini tekshiradi.
     */
    fun verifyChain(document: AcademicDocument, records: List<ApprovalRecord>): ChainVerificationResult {
        val recomputedContentHash = computeContentHash(
            tenantId = document.tenantId,
            documentType = document.documentType.name,
            title = document.title,
            version = document.version,
            contentJson = document.contentJson
        )
        val contentHashValid = recomputedContentHash == document.contentHash

        if (records.isEmpty()) {
            return ChainVerificationResult(
                contentHashValid = contentHashValid,
                chainValid = contentHashValid,
                brokenAtRecordId = null
            )
        }

        var expectedPreviousHash = GENESIS_HASH
        for (record in records) {
            if (record.previousApprovalHash != expectedPreviousHash) {
                return ChainVerificationResult(contentHashValid, chainValid = false, brokenAtRecordId = record.id)
            }
            val expectedApprovalHash = computeApprovalHash(
                documentCode = record.documentCode,
                documentVersion = record.documentVersion,
                stepOrder = record.stepOrder,
                action = record.action,
                actorUserId = record.actorUserId,
                actorRole = record.actorRole,
                contentHash = record.contentHash,
                previousApprovalHash = record.previousApprovalHash,
                timestampUtc = record.createdAtUtc
            )
            if (expectedApprovalHash != record.approvalHash) {
                return ChainVerificationResult(contentHashValid, chainValid = false, brokenAtRecordId = record.id)
            }
            expectedPreviousHash = record.approvalHash
        }

        return ChainVerificationResult(
            contentHashValid = contentHashValid,
            chainValid = contentHashValid,
            brokenAtRecordId = null
        )
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun hmacSha256Hex(data: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        val keySpec = SecretKeySpec(hmacSecret.toByteArray(StandardCharsets.UTF_8), "HmacSHA256")
        mac.init(keySpec)
        val raw = mac.doFinal(data.toByteArray(StandardCharsets.UTF_8))
        return raw.joinToString("") { "%02x".format(it) }
    }
}

data class ChainVerificationResult(
    val contentHashValid: Boolean,
    val chainValid: Boolean,
    val brokenAtRecordId: Long?
)
