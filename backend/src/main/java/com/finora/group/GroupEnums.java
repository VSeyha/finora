package com.finora.group;

public final class GroupEnums {
    private GroupEnums() {}

    public enum GroupStatus { ACTIVE, ARCHIVED }
    public enum MemberType { REGISTERED, GUEST }
    public enum GroupRole { OWNER, ADMIN, MEMBER }
    public enum MemberStatus { INVITED, ACTIVE, REMOVED }
    public enum InvitationStatus { PENDING, ACCEPTED, REJECTED, CANCELLED, EXPIRED }
    public enum SplitType { EQUAL, CUSTOM, PERCENTAGE }
    public enum ExpenseStatus { DRAFT, POSTED, CANCELLED }
    public enum SettlementStatus { PENDING_CONFIRMATION, CONFIRMED, REJECTED, CANCELLED }
    public enum PaymentMethod { CASH, BANK_TRANSFER, EWALLET, OTHER }
}
