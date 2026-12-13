package com.uniface.academic.service

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.client.j2se.MatrixToImageWriter
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.lowagie.text.Document
import com.lowagie.text.Element
import com.lowagie.text.Font
import com.lowagie.text.Image
import com.lowagie.text.PageSize
import com.lowagie.text.Paragraph
import com.lowagie.text.Phrase
import com.lowagie.text.Rectangle
import com.lowagie.text.pdf.PdfPCell
import com.lowagie.text.pdf.PdfPTable
import com.lowagie.text.pdf.PdfWriter
import com.uniface.entity.academic.AcademicDocument
import com.uniface.entity.academic.ApprovalAction
import com.uniface.entity.academic.ApprovalRecord
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.awt.Color
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@Service
class PdfQrStampService(
    private val signatureService: DocumentSignatureService,
    @Value("\${academic.verify.base-url:https://timora.uz/verify/}")
    private val verifyBaseUrl: String,
    @Value("\${academic.pdf.storage-dir:uploads/academic-pdfs}")
    private val storageDir: String
) {

    private val utcFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'UTC'").withZone(ZoneOffset.UTC)

    /**
     * To'liq tasdiqlangan hujjat uchun PDF yaratadi, pastki qismiga (footer/stamp)
     * ZXing QR-kod, barcha bosqich tasdiqlovchilari va hash zanjirini muhrlaydi.
     */
    fun generateStampedPdf(document: AcademicDocument, records: List<ApprovalRecord>): StampedPdfResult {
        val verifyUrl = "${verifyBaseUrl.trimEnd('/')}/${document.documentCode}"
        val qrPngBytes = generateQrPng(verifyUrl, size = 180)

        val baos = ByteArrayOutputStream()
        val pdfDoc = Document(PageSize.A4, 36f, 36f, 36f, 36f)
        PdfWriter.getInstance(pdfDoc, baos)
        pdfDoc.open()

        val titleFont = Font(Font.HELVETICA, 15f, Font.BOLD, Color(20, 35, 70))
        val subFont = Font(Font.HELVETICA, 10f, Font.BOLD, Color(60, 70, 90))
        val bodyFont = Font(Font.HELVETICA, 9.5f, Font.NORMAL, Color.BLACK)
        val monoFont = Font(Font.COURIER, 7.5f, Font.NORMAL, Color(40, 40, 40))

        // 1. Sarlavha va hujjat rekvizitlari
        val header = Paragraph("NEURA ECOSYSTEM — TASDIQLANGAN AKADEMIK HUJJAT", titleFont)
        header.alignment = Element.ALIGN_CENTER
        header.spacingAfter = 8f
        pdfDoc.add(header)

        val metaTable = PdfPTable(2).apply {
            widthPercentage = 100f
            setWidths(floatArrayOf(30f, 70f))
            setSpacingAfter(12f)
        }
        addMetaRow(metaTable, "Hujjat kodi:", document.documentCode, subFont, bodyFont)
        addMetaRow(metaTable, "Turi / Versiya:", "${document.documentType.name} (v${document.version})", subFont, bodyFont)
        addMetaRow(metaTable, "Nomi:", document.title, subFont, bodyFont)
        addMetaRow(metaTable, "Muallif:", document.authorFullName, subFont, bodyFont)
        addMetaRow(metaTable, "Muassasa (Tenant):", document.tenantId, subFont, bodyFont)
        addMetaRow(metaTable, "Holat:", "${document.status.name} (IMMUTABLE)", subFont, bodyFont)
        pdfDoc.add(metaTable)

        // 2. Hujjat mazmuni (kanonik JSON)
        pdfDoc.add(Paragraph("Hujjat mazmuni:", subFont).apply { spacingAfter = 4f })
        val contentBox = PdfPTable(1).apply {
            widthPercentage = 100f
            setSpacingAfter(14f)
        }
        contentBox.addCell(PdfPCell(Phrase(document.contentJson, monoFont)).apply {
            setPadding(8f)
            backgroundColor = Color(248, 250, 252)
            borderColor = Color(203, 213, 225)
        })
        pdfDoc.add(contentBox)

        // 3. Tasdiqlash bosqichlari jadvali
        pdfDoc.add(Paragraph("Elektron tasdiqlash zanjiri (Non-repudiation):", subFont).apply { spacingAfter = 6f })
        val sigTable = PdfPTable(5).apply {
            widthPercentage = 100f
            setWidths(floatArrayOf(8f, 14f, 28f, 22f, 28f))
            setSpacingAfter(16f)
        }
        listOf("#", "Amal", "Tasdiqlovchi / Lavozim", "Vaqt (UTC)", "Shaxsiy Hash (HMAC-SHA256)").forEach { h ->
            sigTable.addCell(PdfPCell(Phrase(h, subFont)).apply {
                backgroundColor = Color(226, 232, 240)
                setPadding(5f)
            })
        }
        records.filter { it.action != ApprovalAction.REJECT }.forEachIndexed { idx, rec ->
            sigTable.addCell(PdfPCell(Phrase((idx + 1).toString(), bodyFont)).apply { setPadding(4f) })
            sigTable.addCell(PdfPCell(Phrase(rec.action.name, bodyFont)).apply { setPadding(4f) })
            sigTable.addCell(PdfPCell(Phrase("${rec.actorFullName}\n(${rec.actorPosition})", bodyFont)).apply { setPadding(4f) })
            sigTable.addCell(PdfPCell(Phrase(utcFormatter.format(rec.createdAtUtc), monoFont)).apply { setPadding(4f) })
            sigTable.addCell(PdfPCell(Phrase(rec.approvalHash, monoFont)).apply { setPadding(4f) })
        }
        pdfDoc.add(sigTable)

        // 4. Pastki QR-kod muhri (Footer / Stamp)
        val footerStamp = PdfPTable(2).apply {
            widthPercentage = 100f
            setWidths(floatArrayOf(22f, 78f))
        }
        val qrImage = Image.getInstance(qrPngBytes).apply {
            scaleToFit(95f, 95f)
        }
        footerStamp.addCell(PdfPCell(qrImage, false).apply {
            border = Rectangle.BOX
            borderColor = Color(30, 64, 175)
            horizontalAlignment = Element.ALIGN_CENTER
            verticalAlignment = Element.ALIGN_MIDDLE
            setPadding(6f)
        })

        val stampInfo = Paragraph().apply {
            add(Phrase("KRIPTOGRAFIK TEKSHIRUV MUHRI\n", subFont))
            add(Phrase("Tekshiruv havolasi: $verifyUrl\n", bodyFont))
            add(Phrase("Content SHA-256: ${document.contentHash}\n", monoFont))
            val lastHash = records.lastOrNull()?.approvalHash ?: DocumentSignatureService.GENESIS_HASH
            add(Phrase("Yakuniy zanjir hash: $lastHash\n", monoFont))
            add(Phrase("Ushbu hujjat Neura UniFace tizimida elektron tasdiqlangan va o'zgarmasdir.", bodyFont))
        }
        footerStamp.addCell(PdfPCell(stampInfo).apply {
            border = Rectangle.BOX
            borderColor = Color(30, 64, 175)
            backgroundColor = Color(239, 246, 255)
            verticalAlignment = Element.ALIGN_MIDDLE
            setPadding(8f)
        })
        pdfDoc.add(footerStamp)

        pdfDoc.close()

        val pdfBytes = baos.toByteArray()
        val pdfSha256 = signatureService.sha256Hex(pdfBytes)
        val savedPath = savePdfToDisk(document.documentCode, document.version, pdfBytes)

        return StampedPdfResult(
            storagePath = savedPath.toString(),
            pdfSha256Hash = pdfSha256,
            pdfBytes = pdfBytes,
            verifyUrl = verifyUrl
        )
    }

    fun readPdfBytes(storagePath: String): ByteArray {
        return Files.readAllBytes(Paths.get(storagePath))
    }

    private fun generateQrPng(content: String, size: Int): ByteArray {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 1,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
        val out = ByteArrayOutputStream()
        MatrixToImageWriter.writeToStream(matrix, "PNG", out)
        return out.toByteArray()
    }

    private fun savePdfToDisk(documentCode: String, version: Int, bytes: ByteArray): Path {
        val dir = Paths.get(storageDir).toAbsolutePath().normalize()
        Files.createDirectories(dir)
        val filePath = dir.resolve("${documentCode}_v${version}.pdf")
        Files.write(filePath, bytes)
        return filePath
    }

    private fun addMetaRow(table: PdfPTable, label: String, value: String, labelFont: Font, valueFont: Font) {
        table.addCell(PdfPCell(Phrase(label, labelFont)).apply {
            backgroundColor = Color(241, 245, 249)
            setPadding(5f)
        })
        table.addCell(PdfPCell(Phrase(value, valueFont)).apply {
            setPadding(5f)
        })
    }
}

data class StampedPdfResult(
    val storagePath: String,
    val pdfSha256Hash: String,
    val pdfBytes: ByteArray,
    val verifyUrl: String
)
