package com.uniface.academic.controller

import com.uniface.academic.service.DocumentWorkflowService
import com.uniface.academic.service.PublicDocumentVerificationView
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/public/documents")
class PublicDocumentVerifyController(
    private val workflowService: DocumentWorkflowService
) {

    @GetMapping("/verify/{code}")
    fun verifyDocument(@PathVariable code: String): ResponseEntity<PublicDocumentVerificationView> {
        return ResponseEntity.ok(workflowService.verifyByDocumentCode(code))
    }
}
