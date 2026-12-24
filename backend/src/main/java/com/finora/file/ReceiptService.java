package com.finora.file;

import com.finora.common.error.FinoraException;
import com.finora.transaction.TransactionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class ReceiptService {

    private static final long MAX_FILE_BYTES = 5L * 1024 * 1024; // 5 MB
    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp", "application/pdf"
    );

    private final ReceiptRepository receiptRepository;
    private final TransactionRepository transactionRepository;
    private final Path storageRoot;

    public ReceiptService(
            ReceiptRepository receiptRepository,
            TransactionRepository transactionRepository,
            @Value("${finora.storage.local-path:./data/receipts}") String localPath
    ) {
        this.receiptRepository = receiptRepository;
        this.transactionRepository = transactionRepository;
        this.storageRoot = Path.of(localPath).toAbsolutePath().normalize();
    }

    public record ReceiptResponse(
            UUID id,
            UUID transactionId,
            String originalFilename,
            String contentType,
            long fileSizeBytes,
            Instant createdAt
    ) {
        static ReceiptResponse from(Receipt r) {
            return new ReceiptResponse(
                    r.getId(), r.getTransactionId(), r.getOriginalFilename(),
                    r.getContentType(), r.getFileSizeBytes(), r.getCreatedAt()
            );
        }
    }

    public record ReceiptDownload(String filename, String contentType, byte[] bytes) {}

    @Transactional(readOnly = true)
    public List<ReceiptResponse> listReceipts(UUID userId, UUID transactionId) {
        ensureTransactionOwned(userId, transactionId);
        return receiptRepository.findByTransactionIdAndUserIdOrderByCreatedAtDesc(transactionId, userId).stream()
                .map(ReceiptResponse::from)
                .toList();
    }

    @Transactional
    public ReceiptResponse uploadReceipt(UUID userId, UUID transactionId, MultipartFile file) {
        ensureTransactionOwned(userId, transactionId);

        if (file == null || file.isEmpty()) {
            throw FinoraException.badRequest("empty-file", "Receipt file is required.");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw FinoraException.badRequest("file-too-large", "Receipt file must not exceed 5 MB.");
        }
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_MIME_TYPES.contains(contentType.toLowerCase())) {
            throw FinoraException.badRequest("invalid-file-type", "Allowed receipt types: JPEG, PNG, WEBP, PDF.");
        }

        String originalName = file.getOriginalFilename() != null ? Path.of(file.getOriginalFilename()).getFileName().toString() : "receipt";
        String key = userId + "/" + transactionId + "/" + UUID.randomUUID() + "-" + originalName.replaceAll("[^a-zA-Z0-9._-]", "_");

        try {
            Path target = storageRoot.resolve(key).normalize();
            if (!target.startsWith(storageRoot)) {
                throw FinoraException.badRequest("invalid-path", "Invalid receipt path.");
            }
            Files.createDirectories(target.getParent());
            Files.write(target, file.getBytes());
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to store receipt file", ex);
        }

        Receipt receipt = new Receipt();
        receipt.setUserId(userId);
        receipt.setTransactionId(transactionId);
        receipt.setStorageKey(key);
        receipt.setOriginalFilename(originalName);
        receipt.setContentType(contentType);
        receipt.setFileSizeBytes(file.getSize());
        return ReceiptResponse.from(receiptRepository.save(receipt));
    }

    @Transactional(readOnly = true)
    public ReceiptDownload downloadReceipt(UUID userId, UUID transactionId, UUID receiptId) {
        Receipt receipt = receiptRepository.findByIdAndTransactionIdAndUserId(receiptId, transactionId, userId)
                .orElseThrow(() -> FinoraException.notFound("receipt-not-found", "Receipt not found."));
        try {
            Path target = storageRoot.resolve(receipt.getStorageKey()).normalize();
            byte[] bytes = Files.readAllBytes(target);
            return new ReceiptDownload(receipt.getOriginalFilename(), receipt.getContentType(), bytes);
        } catch (IOException ex) {
            throw FinoraException.notFound("receipt-file-missing", "Receipt file could not be read from storage.");
        }
    }

    @Transactional
    public void deleteReceipt(UUID userId, UUID transactionId, UUID receiptId) {
        Receipt receipt = receiptRepository.findByIdAndTransactionIdAndUserId(receiptId, transactionId, userId)
                .orElseThrow(() -> FinoraException.notFound("receipt-not-found", "Receipt not found."));
        try {
            Files.deleteIfExists(storageRoot.resolve(receipt.getStorageKey()).normalize());
        } catch (IOException ignored) {
            // Best-effort file cleanup
        }
        receiptRepository.delete(receipt);
    }

    private void ensureTransactionOwned(UUID userId, UUID transactionId) {
        if (transactionRepository.findByIdAndUserIdAndDeletedAtIsNull(transactionId, userId).isEmpty()) {
            throw FinoraException.notFound("transaction-not-found", "Transaction not found.");
        }
    }
}
