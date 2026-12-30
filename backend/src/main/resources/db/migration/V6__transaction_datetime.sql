-- =============================================================================
-- Finora V6: Upgrade transactions.transaction_date & transfers.transfer_date
-- from DATE to TIMESTAMP (DateTime) while preserving existing historical dates
-- =============================================================================

ALTER TABLE transactions
    ALTER COLUMN transaction_date TYPE TIMESTAMP
    USING transaction_date::timestamp;

ALTER TABLE transfers
    ALTER COLUMN transfer_date TYPE TIMESTAMP
    USING transfer_date::timestamp;
