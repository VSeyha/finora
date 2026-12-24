package com.finora.file;

import com.finora.common.security.AuthenticatedUser;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/transactions/{transactionId}/receipts")
public class ReceiptController {

    private final ReceiptService receiptService;

    public ReceiptController(ReceiptService receiptService) {
        this.receiptService = receiptService;
    }

    @GetMapping
    public List<ReceiptService.ReceiptResponse> listReceipts(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID transactionId
    ) {
        return receiptService.listReceipts(currentUser.id(), transactionId);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ReceiptService.ReceiptResponse> uploadReceipt(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID transactionId,
            @RequestPart("file") MultipartFile file
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(receiptService.uploadReceipt(currentUser.id(), transactionId, file));
    }

    @GetMapping("/{receiptId}")
    public ResponseEntity<byte[]> downloadReceipt(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID transactionId,
            @PathVariable UUID receiptId
    ) {
        ReceiptService.ReceiptDownload download = receiptService.downloadReceipt(currentUser.id(), transactionId, receiptId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(download.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(download.filename()).build().toString())
                .body(download.bytes());
    }

    @DeleteMapping("/{receiptId}")
    public ResponseEntity<Void> deleteReceipt(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID transactionId,
            @PathVariable UUID receiptId
    ) {
        receiptService.deleteReceipt(currentUser.id(), transactionId, receiptId);
        return ResponseEntity.noContent().build();
    }
}
